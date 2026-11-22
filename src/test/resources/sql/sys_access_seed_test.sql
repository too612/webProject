-- Run only against an empty, disposable database with the operating access DDL installed.
\set ON_ERROR_STOP on
INSERT INTO public.com_corp (tenant_id, branch_id, corp_name, business_registration_number, chief_name, created_by)
VALUES (1, 1, 'Baseline', 'fixture-1-1', 'test', 'test'),
       (101, 2, 'Other branch', 'fixture-101-2', 'test', 'test');

\ir '..\\..\\..\\..\\docs\\table_seed\\sys_role_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_program_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_role_program_permission_seed.sql'
\set source_timezone Asia/Seoul
\set source_utc_offset_minutes 540
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_role_seed.sql'

DO $$
DECLARE
    target record;
    row_count bigint;
    valid_count bigint;
BEGIN
    FOR target IN SELECT * FROM (VALUES
        ('sys_role', 3), ('sys_program', 4), ('sys_role_program_permission', 12), ('sys_user_role', 3)
    ) AS targets(table_name, expected_count)
    LOOP
        EXECUTE format('
            SELECT count(*), count(*) FILTER (WHERE NOT is_deleted
                AND deleted_at IS NULL AND deleted_by IS NULL
                AND created_by = ''system'' AND updated_by = ''system''
                AND created_at = updated_at AND created_at >= transaction_timestamp() - interval ''5 minutes''
                AND created_ip = inet ''0.0.0.0'' AND updated_ip = inet ''0.0.0.0'')
            FROM public.%I WHERE (tenant_id, branch_id) = (1, 1)', target.table_name)
        INTO row_count, valid_count;
        IF row_count <> target.expected_count OR valid_count <> row_count THEN
            RAISE EXCEPTION 'Invalid baseline scope or audit fields in %', target.table_name;
        END IF;
        EXECUTE format('SELECT count(*) FROM public.%I WHERE (tenant_id, branch_id) <> (1, 1)', target.table_name)
        INTO row_count;
        IF row_count <> 0 THEN
            RAISE EXCEPTION 'Baseline seed wrote outside (1, 1) in %', target.table_name;
        END IF;
    END LOOP;
END;
$$;
