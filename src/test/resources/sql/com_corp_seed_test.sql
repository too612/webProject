-- Run only against an empty, disposable database with tenant and organization DDL installed.
BEGIN;
COMMIT;
\ir '..\\..\\..\\..\\docs\\table_seed\\com_corp_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_corp) <> 1
       OR NOT EXISTS (
           SELECT 1 FROM public.com_corp WHERE (tenant_id, branch_id) = (1, 1)
             AND domain_name = 'www.church.co.kr' AND created_by = 'system' AND updated_by = 'system'
             AND updated_at = created_at AND created_ip = inet '0.0.0.0' AND updated_ip = inet '0.0.0.0'
             AND NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL
       ) THEN
        RAISE EXCEPTION 'Organization seed scope or audit initialization is invalid';
    END IF;
END;
$$;
