-- Run only against an empty, disposable database with the history and com_corp DDL installed.
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test'),
    (102, 1, NULL, 'B1', 'test-102-1', 'test', true, 'test');
COMMIT;

SELECT setval('public.com_history_history_id_seq', 10000, true);
SELECT setval('public.com_history_event_event_id_seq', 10000, true);
\ir '..\\..\\..\\..\\docs\\table_seed\\com_history_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\com_history_event_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_history WHERE tenant_id = 1 AND branch_id = 1) <> 40
       OR EXISTS (SELECT 1 FROM public.com_history WHERE (tenant_id, branch_id) <> (1, 1))
       OR NOT EXISTS (SELECT 1 FROM public.com_history_event WHERE tenant_id = 1 AND branch_id = 1)
       OR EXISTS (SELECT 1 FROM public.com_history_event WHERE (tenant_id, branch_id) <> (1, 1))
       OR EXISTS (
           SELECT 1 FROM public.com_history
           WHERE is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
              OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
              OR updated_at IS DISTINCT FROM created_at
              OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
       )
       OR EXISTS (
           SELECT 1 FROM public.com_history_event
           WHERE is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
              OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
              OR updated_at IS DISTINCT FROM created_at
              OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
       )
       OR (SELECT last_value FROM public.com_history_history_id_seq) < 10000
       OR (SELECT last_value FROM public.com_history_event_event_id_seq) < 10000 THEN
        RAISE EXCEPTION 'History seed data, metadata, or sequence is invalid';
    END IF;
END;
$$;
