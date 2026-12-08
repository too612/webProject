-- Run only against an empty, disposable database with the operating access DDL installed.
\set ON_ERROR_STOP on
INSERT INTO public.com_corp (tenant_id, branch_id, corp_name, business_registration_number, chief_name, created_by)
VALUES (1, 1, 'Baseline', 'fixture-1-1', 'test', 'test'),
       (101, 2, 'Other branch', 'fixture-101-2', 'test', 'test');

INSERT INTO public.hrm_person (tenant_id, branch_id, employee_no, name_ko, created_by)
VALUES (1, 1, '000028', 'Test person', 'test');

\ir '..\\..\\..\\..\\docs\\table_seed\\sys_role_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_program_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_program_action_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_role_program_action_seed.sql'
\set source_timezone Asia/Seoul
\set source_utc_offset_minutes 540
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_role_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_program_action_seed.sql'

DO $$
DECLARE
    target record;
    row_count bigint;
    valid_count bigint;
BEGIN
    FOR target IN SELECT * FROM (VALUES
        ('sys_role', 4), ('sys_program', 17), ('sys_program_action', 102),
        ('sys_role_program_action', 129), ('sys_user_role', 2), ('sys_user_program_action', 1)
    ) AS targets(table_name, expected_count)
    LOOP
        EXECUTE format('
            SELECT count(*), count(*) FILTER (WHERE NOT is_deleted
                AND deleted_at IS NULL AND deleted_by IS NULL
                AND created_by = ''system'' AND updated_by IS NULL
                AND created_at >= transaction_timestamp() - interval ''5 minutes''
                AND created_ip IS NULL AND updated_ip IS NULL)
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
    IF NOT EXISTS (
        SELECT 1 FROM public.sys_user_role ur
        JOIN public.sys_user u USING (tenant_id, branch_id, user_id)
        WHERE ur.tenant_id = 1 AND ur.branch_id = 1
          AND ur.user_id = 'person_000028' AND ur.role_id = 'R_GEN_001'
          AND ur.is_active AND NOT ur.is_deleted AND u.use_yn = 'N'
    ) THEN
        RAISE EXCEPTION 'Expected inactive user and general role assignment are missing';
    END IF;
END;
$$;
