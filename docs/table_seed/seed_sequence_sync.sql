-- 실행: psql -X -v ON_ERROR_STOP=1 -f docs\seed_sequence_sync.sql
-- 현재 docs\table_seed의 명시 ID와 해당 DDL의 serial/identity만 대상이다.
-- com_chat_knowledge.knowledge_id, com_history.history_id,
-- com_history_event.event_id, hrm_worship_time.time_id,
-- sys_scheduler_history.history_id, sys_user.user_seq,
-- sys_terms_policy.terms_id, sys_user_terms_consent.consent_id,
-- org_history_year.history_id, org_history_event.event_id.
-- 다른 seed의 키는 해당 DDL에서 시퀀스로 발급하지 않는다.
--
-- 사전 조건: 대상 DB/DDL과 복구 가능한 백업을 확인하고 seed 적재를 완료한다.
-- 모든 사업장의 대상 테이블 쓰기와 시퀀스 ID 발급을 중지한다. 캐시된 ID를
-- 가진 기존 DB 세션도 종료하고, 작업이 끝날 때까지 새 발급 세션을 열지 않는다.
-- 대상 테이블과 시퀀스를 읽고 ALTER할 권한이 필요하다. public 스키마만 처리한다.
-- 전체 행(삭제 행 포함)의 최대 ID와 시퀀스 예약 상한을 사용한다.
-- 증가폭 1, NO CYCLE 시퀀스만 허용하며 부족한 경우에만 앞으로 이동한다.
-- ALTER SEQUENCE RESTART는 트랜잭션에 참여한다. 오류 시 중단하고 원인을
-- 확인한 후 재실행한다. 다른 seed 또는 별도 이관 대상은 별도로 조사한다.

\set ON_ERROR_STOP on
BEGIN;

DO $sync$
DECLARE
    target record;
    sequence_name text;
    sequence_oid oid;
    seen_sequences oid[] := ARRAY[]::oid[];
    sequence_increment bigint;
    sequence_max bigint;
    sequence_cycles boolean;
    last_reserved bigint;
    was_called boolean;
    table_max bigint;
    restart_at numeric;
BEGIN
    FOR target IN
        SELECT * FROM (VALUES
            ('com_chat_knowledge', 'knowledge_id'),
            ('com_history', 'history_id'),
            ('com_history_event', 'event_id'),
            ('hrm_worship_time', 'time_id'),
            ('sys_scheduler_history', 'history_id'),
            ('sys_user', 'user_seq'),
            ('sys_terms_policy', 'terms_id'),
            ('sys_user_terms_consent', 'consent_id'),
            ('org_history_year', 'history_id'),
            ('org_history_event', 'event_id')
        ) AS targets(table_name, column_name)
    LOOP
        sequence_name := pg_get_serial_sequence(format('public.%I', target.table_name), target.column_name);
        IF sequence_name IS NULL THEN
            RAISE EXCEPTION 'Missing owned sequence for public.%.%', target.table_name, target.column_name;
        END IF;
        sequence_oid := sequence_name::regclass::oid;
        IF sequence_oid = ANY(seen_sequences) THEN
            RAISE EXCEPTION 'Sequence % is shared by multiple targets', sequence_name;
        END IF;
        seen_sequences := array_append(seen_sequences, sequence_oid);

        SELECT seqincrement, seqmax, seqcycle
          INTO STRICT sequence_increment, sequence_max, sequence_cycles
          FROM pg_sequence WHERE seqrelid = sequence_oid;
        IF sequence_increment <> 1 OR sequence_cycles THEN
            RAISE EXCEPTION 'Sequence % must use INCREMENT 1 NO CYCLE', sequence_name;
        END IF;
        EXECUTE format('SELECT last_value, is_called FROM %s', sequence_oid::regclass)
           INTO STRICT last_reserved, was_called;
        EXECUTE format('SELECT max(%I) FROM public.%I', target.column_name, target.table_name)
           INTO table_max;

        -- is_called=false means last_value itself has not yet been issued.
        restart_at := NULL;
        IF table_max IS NOT NULL AND
           (table_max > last_reserved OR (table_max = last_reserved AND NOT was_called)) THEN
            restart_at := table_max::numeric + 1;
        ELSIF was_called AND last_reserved = sequence_max THEN
            RAISE EXCEPTION 'Sequence % is exhausted', sequence_name;
        END IF;
        IF restart_at IS NOT NULL THEN
            IF restart_at > sequence_max THEN
                RAISE EXCEPTION 'Sequence % cannot advance beyond table maximum %', sequence_name, table_max;
            END IF;
            EXECUTE format('ALTER SEQUENCE %s RESTART WITH %s', sequence_oid::regclass, restart_at);
            RAISE NOTICE '%.%: maximum %, % restarted at %',
                target.table_name, target.column_name, table_max, sequence_name, restart_at;
        ELSE
            RAISE NOTICE '%.%: maximum %, % unchanged (last %, called %)',
                target.table_name, target.column_name, table_max, sequence_name, last_reserved, was_called;
        END IF;
    END LOOP;
END
$sync$;

COMMIT;
