-- "DEV" 역할이 준비된 빈 격리 PostgreSQL 16 DB에서만 실행:
-- psql -X -v ON_ERROR_STOP=1 -f src\test\resources\sql\seed_sequence_sync_test.sql
CREATE EXTENSION pg_trgm;
\ir '..\\..\\..\\..\\docs\\table\\com_chat_knowledge.sql'
\ir '..\\..\\..\\..\\docs\\table\\com_history.sql'
\ir '..\\..\\..\\..\\docs\\table\\com_history_event.sql'
\ir '..\\..\\..\\..\\docs\\table\\hrm_worship_time.sql'
\ir '..\\..\\..\\..\\docs\\table\\sys_scheduler_job.sql'
\ir '..\\..\\..\\..\\docs\\table\\sys_scheduler_history.sql'
\ir '..\\..\\..\\..\\docs\\table\\sys_user.sql'
\ir '..\\..\\..\\..\\docs\\table\\sys_terms_policy.sql'
\ir '..\\..\\..\\..\\docs\\table\\sys_user_terms_consent.sql'
\ir '..\\..\\..\\..\\docs\\table\\org_history_year.sql'
\ir '..\\..\\..\\..\\docs\\table\\org_history_event.sql'

INSERT INTO public.com_history
    (tenant_id, branch_id, history_id, year_label, year_no, created_by)
VALUES (1, 1, 12, '2020', 2020, 'test');
INSERT INTO public.com_history
    (tenant_id, branch_id, history_id, year_label, year_no, created_by, is_deleted, deleted_at, deleted_by)
VALUES (2, 1, 50, '2021', 2021, 'test', true, now(), 'test');
INSERT INTO public.com_chat_knowledge
    (tenant_id, branch_id, knowledge_id, intent_code, keywords, answer_template, created_by)
VALUES (1, 1, 1, 'TEST', 'test', 'test', 'test');
INSERT INTO public.hrm_worship_time
    (tenant_id, branch_id, time_id, category, title, "time", created_by)
VALUES (1, 1, 20, 'test', 'test', 'test', 'test');
INSERT INTO public.sys_terms_policy
    (tenant_id, branch_id, terms_id, terms_type, terms_version, title, content, effective_from, created_by)
VALUES (1, 1, 37, 'TERMS', 'test', 'test', 'test', now(), 'test');
INSERT INTO public.org_history_year (tenant_id, branch_id, history_id, year_label, year_no, created_by)
VALUES (1, 1, 40, '2020', 2020, 'test');
INSERT INTO public.org_history_event (tenant_id, branch_id, event_id, history_id, event_date, description, created_by)
VALUES (1, 1, 167, 40, '01.01', 'test', 'test');

SELECT setval('public.hrm_worship_time_time_id_seq', 100, true);
-- nextval이 반환한 1보다 높은 예약 상한 10도 지켜야 한다.
ALTER SEQUENCE public.sys_user_user_seq_seq CACHE 10;
SELECT nextval('public.sys_user_user_seq_seq');
\connect -

\ir '..\\..\\..\\..\\docs\\seed_sequence_sync.sql'

DO $test$
BEGIN
    IF nextval('public.com_history_history_id_seq') <> 51
       OR nextval('public.com_chat_knowledge_knowledge_id_seq') <> 2
       OR nextval('public.hrm_worship_time_time_id_seq') <> 101
       OR nextval('public.com_history_event_event_id_seq') <> 1
       OR nextval('public.sys_terms_policy_terms_id_seq') <> 38
       OR nextval('public.sys_user_terms_consent_consent_id_seq') <> 1
       OR nextval('public.sys_scheduler_history_history_id_seq') <> 1
       OR nextval('public.org_history_year_history_id_seq') <> 41
       OR nextval('public.org_history_event_event_id_seq') <> 168
       OR nextval('public.sys_user_user_seq_seq') <> 11 THEN
        RAISE EXCEPTION 'seed sequence synchronization failed';
    END IF;
END
$test$;

-- 두 번째 실행도 이미 발급한 값보다 역행하지 않는다.
\ir '..\\..\\..\\..\\docs\\seed_sequence_sync.sql'
DO $test$
BEGIN
    IF nextval('public.com_history_history_id_seq') <> 52
       OR nextval('public.com_chat_knowledge_knowledge_id_seq') <> 3
       OR nextval('public.hrm_worship_time_time_id_seq') <> 102 THEN
        RAISE EXCEPTION 'repeat synchronization moved a sequence backwards';
    END IF;
END
$test$;

