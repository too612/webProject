-- Run only against an empty disposable database with the tenant and reference DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test'),
    (102, 1, NULL, 'B1', 'test-102-1', 'test', true, 'test');
COMMIT;


SELECT setval(pg_get_serial_sequence('public.com_chat_knowledge', 'knowledge_id'), 1000, true);
SELECT setval(pg_get_serial_sequence('public.hrm_worship_time', 'time_id'), 1000, true);
\ir '..\\..\\..\\..\\docs\\table_seed\\com_chat_knowledge_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\hrm_worship_time_seed.sql'

DO $$
DECLARE
    knowledge_count bigint;
    worship_count bigint;
BEGIN
    SELECT count(*) INTO knowledge_count FROM public.com_chat_knowledge WHERE (tenant_id, branch_id) = (1, 1);
    SELECT count(*) INTO worship_count FROM public.hrm_worship_time WHERE (tenant_id, branch_id) = (1, 1);
    IF knowledge_count = 0 OR worship_count = 0 THEN
        RAISE EXCEPTION 'Reference seed did not populate both operating tables';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.com_chat_knowledge WHERE (tenant_id, branch_id) <> (1, 1)
          OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
          OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
          OR updated_at IS DISTINCT FROM created_at
          OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
    ) OR EXISTS (
        SELECT 1 FROM public.hrm_worship_time WHERE (tenant_id, branch_id) <> (1, 1)
          OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
          OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
          OR updated_at IS DISTINCT FROM created_at
          OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
    ) THEN
        RAISE EXCEPTION 'Reference seed audit values were not preserved';
    END IF;
    IF nextval(pg_get_serial_sequence('public.com_chat_knowledge', 'knowledge_id')) <= 1000
       OR nextval(pg_get_serial_sequence('public.hrm_worship_time', 'time_id')) <= 1000 THEN
        RAISE EXCEPTION 'Seed moved a sequence backwards';
    END IF;
    INSERT INTO public.hrm_worship_time (tenant_id, branch_id, category, title, "time", created_by)
    VALUES (102, 99, 'test', 'test', 'test', 'test');
    IF NOT EXISTS (SELECT 1 FROM public.hrm_worship_time WHERE tenant_id = 102 AND branch_id = 99 AND title = 'test') THEN
        RAISE EXCEPTION 'Worship row unexpectedly requires a com_corp reference';
    END IF;
END;
$$;
