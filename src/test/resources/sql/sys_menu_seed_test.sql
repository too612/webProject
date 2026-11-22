-- Run only against an empty disposable database with the tenant and menu DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test'),
    (102, 1, NULL, 'B1', 'test-102-1', 'test', true, 'test');
COMMIT;

\ir '..\\..\\..\\..\\docs\\table_seed\\sys_menu_seed.sql'

DO $$
DECLARE
    first_count bigint;
BEGIN
    SELECT count(*) INTO first_count FROM public.sys_menu WHERE tenant_id = 1 AND branch_id = 1;
    IF first_count = 0 OR EXISTS (
        SELECT 1 FROM public.sys_menu WHERE (tenant_id, branch_id) <> (1, 1)
           OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
           OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
           OR updated_at IS DISTINCT FROM created_at
           OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
    ) THEN
        RAISE EXCEPTION 'Menu seed scope or audit initialization is invalid';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.sys_menu
        WHERE tenant_id = 1 AND branch_id = 1 AND menu_id = 'M_MAIN_01'
          AND up_menu_id = 'M_MAIN' AND path = '/about/pastor'
    ) THEN
        RAISE EXCEPTION 'Menu parent or route not preserved';
    END IF;
    INSERT INTO public.sys_menu (tenant_id, branch_id, menu_id, menu_nm, up_menu_id, created_by)
    VALUES (1, 2, 'child', 'Child', 'M_MAIN', 'test');
    IF NOT EXISTS (
        SELECT 1 FROM public.sys_menu
        WHERE tenant_id = 1 AND branch_id = 2 AND menu_id = 'child' AND up_menu_id = 'M_MAIN'
    ) THEN
        RAISE EXCEPTION 'Menu with external parent was not preserved';
    END IF;
END;
$$;
