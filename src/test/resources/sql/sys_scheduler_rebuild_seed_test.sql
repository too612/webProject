-- Run only against an empty, disposable database with tenant and scheduler DDL installed.
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test'),
    (102, 1, NULL, 'B1', 'test-102-1', 'test', true, 'test');
COMMIT;
SELECT setval('public.sys_scheduler_history_history_id_seq', 10000, true);
\set tenant_id 1
\set branch_id 1
\set source_created_by verified_source_actor
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_scheduler_job_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_scheduler_history_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.sys_scheduler_job WHERE (tenant_id, branch_id) = (1, 1)) <> 1
       OR (SELECT count(*) FROM public.sys_scheduler_history WHERE (tenant_id, branch_id) = (1, 1)) <> 1
       OR EXISTS (
           SELECT 1 FROM public.sys_scheduler_job WHERE (tenant_id, branch_id) <> (1, 1)
              OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
              OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
              OR updated_at IS DISTINCT FROM created_at
              OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
       )
       OR EXISTS (
           SELECT 1 FROM public.sys_scheduler_history WHERE created_by <> 'verified_source_actor'
             OR created_at IS DISTINCT FROM reg_dtm
       )
       OR (SELECT last_value FROM public.sys_scheduler_history_history_id_seq) < 10000 THEN
        RAISE EXCEPTION 'Scheduler seed or audit metadata was not preserved';
    END IF;
    BEGIN
        INSERT INTO public.sys_scheduler_history
            (tenant_id,branch_id,job_code,trigger_type,status,started_at,instance_id,created_by)
        VALUES (102,1,'HRM_ASSIGNMENT_SYNC','MANUAL','RUNNING',now(),'test','test');
        RAISE EXCEPTION 'Another branch job was accepted';
    EXCEPTION WHEN foreign_key_violation THEN NULL;
    END;
END;
$$;
