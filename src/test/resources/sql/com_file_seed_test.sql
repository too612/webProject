-- Run only against an empty, disposable database with tenant and file DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (101, 1, NULL, 'A1', 'test-101-1', 'test', true, 'test'),
    (101, 2, NULL, 'A2', 'test-101-2', 'test', true, 'test');
COMMIT;

SELECT setval(pg_get_serial_sequence('public.com_file', 'file_id'), 100, true);
INSERT INTO public.com_file
    (tenant_id, branch_id, file_id, pgm_id, ref_id, org_file_nm, stored_file_nm, created_by)
VALUES (101, 1, 30, 'test', 'test', 'test', 'test', 'test');

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_file WHERE tenant_id = 101 AND branch_id = 1) <> 1
       OR EXISTS (
           SELECT 1 FROM public.com_file WHERE tenant_id = 101 AND branch_id = 1
           AND (pgm_id <> 'test' OR created_by <> 'test'
                OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL)
       ) THEN
        RAISE EXCEPTION 'File fixture scope or audit initialization is invalid';
    END IF;
    IF nextval(pg_get_serial_sequence('public.com_file', 'file_id')) <> 101 THEN
        RAISE EXCEPTION 'File sequence moved backwards';
    END IF;
    BEGIN
        INSERT INTO public.com_file (tenant_id, branch_id, file_id, pgm_id, ref_id, org_file_nm, stored_file_nm, created_by)
        VALUES (101, 2, 30, 'test', 'test', 'test', 'test', 'test');
        RAISE EXCEPTION 'A source file ID was copied to another branch';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;
    BEGIN
        UPDATE public.com_file SET is_deleted = true
        WHERE tenant_id = 101 AND branch_id = 1 AND file_id = 30;
        RAISE EXCEPTION 'Deletion without verified metadata was accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
END;
$$;
