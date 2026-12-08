-- Run only against a disposable, empty database named bootstrap_test_* with church_owner and church_app roles.
\set ON_ERROR_STOP on
SELECT current_database() AS confirm_database,
       left(current_database(), 15) = 'bootstrap_test_' AS bootstrap_safe
\gset
\if :bootstrap_safe
\else
DO $$ BEGIN RAISE EXCEPTION 'A disposable bootstrap_test_* database is required'; END $$;
\endif

\set source_utc_offset_minutes 540
\set source_created_by fixture
\set source_creators '{"10":"fixture","11":"fixture","12":"fixture"}'
\set church_domain '192.0.2.10'
\ir ../../../../docs/table/create_all.sql
\ir ../../../../docs/table_seed/load_all.sql

DO $test$
DECLARE
    target record;
    sequence_name text;
    table_max bigint;
    sequence_last bigint;
    sequence_called boolean;
BEGIN
    IF (SELECT count(*) FROM pg_tables WHERE schemaname = 'public') <> 48 THEN
        RAISE EXCEPTION 'Expected 48 application tables';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_tables WHERE schemaname = 'public' AND tableowner <> 'church_owner')
       OR NOT has_table_privilege('church_app', 'public.com_corp', 'SELECT')
       OR NOT has_table_privilege('church_app', 'public.com_corp', 'INSERT')
       OR NOT has_table_privilege('church_app', 'public.com_corp', 'UPDATE')
       OR NOT has_table_privilege('church_app', 'public.com_corp', 'DELETE')
       OR has_table_privilege('church_app', 'public.com_corp', 'TRUNCATE')
       OR has_table_privilege('church_app', 'public.sys_permission_history', 'UPDATE')
       OR has_table_privilege('church_app', 'public.sys_permission_history', 'DELETE')
       OR has_table_privilege('church_app', 'public.sys_permission_history', 'TRUNCATE')
       OR NOT EXISTS (SELECT 1 FROM pg_proc WHERE oid = 'public.fn_sys_user_terms_consent_snapshot()'::regprocedure
                      AND pg_get_userbyid(proowner) = 'church_owner')
       OR NOT has_sequence_privilege('church_app', pg_get_serial_sequence('public.sys_user', 'user_seq'), 'USAGE') THEN
        RAISE EXCEPTION 'Application owner or permissions are invalid';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.com_corp WHERE domain_name = '192.0.2.10') THEN
        RAISE EXCEPTION 'Supplied church host was not inserted';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.sys_user WHERE user_id = 'admin')
       OR (SELECT count(*) FROM public.sys_user_terms_consent) <> 3
       OR NOT EXISTS (SELECT 1 FROM public.hrm_person_assignment)
       OR NOT EXISTS (SELECT 1 FROM public.org_history_event) THEN
        RAISE EXCEPTION 'Expected baseline data is missing';
    END IF;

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
            RAISE EXCEPTION 'Missing sequence for %.%', target.table_name, target.column_name;
        END IF;
        EXECUTE format('SELECT max(%I) FROM public.%I', target.column_name, target.table_name)
            INTO table_max;
        EXECUTE format('SELECT last_value, is_called FROM %s', sequence_name::regclass)
            INTO sequence_last, sequence_called;
        IF table_max IS NOT NULL AND
           (sequence_last < table_max OR (sequence_last = table_max AND NOT sequence_called)) THEN
            RAISE EXCEPTION 'Sequence % does not advance past its table maximum', sequence_name;
        END IF;
    END LOOP;
END
$test$;
