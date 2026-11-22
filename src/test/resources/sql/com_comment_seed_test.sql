-- Run only against an empty, disposable database with tenant and comment DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test');
COMMIT;

SELECT setval(pg_get_serial_sequence('public.com_comment', 'comment_id'), 100, true);
INSERT INTO public.com_comment
    (tenant_id, branch_id, comment_id, pgm_id, ref_id, parent_comment_id, ins_id, created_by)
VALUES
    (1, 1, 1, 'post', '1', NULL, 'test', 'test'),
    (1, 1, 9, 'post', '1', 1, '', 'test');

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_comment WHERE (tenant_id, branch_id) = (1, 1)) <> 2
       OR EXISTS (
           SELECT 1 FROM public.com_comment WHERE (tenant_id, branch_id) <> (1, 1)
              OR created_by <> 'test'
              OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
       ) OR NOT EXISTS (
           SELECT 1 FROM public.com_comment WHERE (tenant_id, branch_id) = (1, 1)
           AND comment_id = 9 AND ins_id = ''
       ) THEN
        RAISE EXCEPTION 'Comment fixture scope or audit initialization is invalid';
    END IF;
    IF nextval(pg_get_serial_sequence('public.com_comment', 'comment_id')) <> 101 THEN
        RAISE EXCEPTION 'Comment sequence moved backwards';
    END IF;
    INSERT INTO public.com_comment (tenant_id, branch_id, comment_id, pgm_id, ref_id, parent_comment_id, created_by)
    VALUES (1, 2, 1000, 'test', 'test', 1, 'test');
    IF NOT EXISTS (
        SELECT 1 FROM public.com_comment
        WHERE (tenant_id, branch_id) = (1, 2) AND comment_id = 1000 AND parent_comment_id = 1
    ) THEN
        RAISE EXCEPTION 'Comment with external parent was not preserved';
    END IF;
    BEGIN
        INSERT INTO public.com_comment (tenant_id, branch_id, comment_id, pgm_id, ref_id, created_by)
        VALUES (1, 2, 1, 'test', 'test', 'test');
        RAISE EXCEPTION 'A source comment ID was copied to another branch';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;
    BEGIN
        UPDATE public.com_comment SET is_deleted = true
        WHERE (tenant_id, branch_id) = (1, 1) AND comment_id = 1;
        RAISE EXCEPTION 'Deletion without verified metadata was accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
END;
$$;
