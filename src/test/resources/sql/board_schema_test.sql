-- Run only against an empty, disposable database with tenant and board DDL installed.
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (101, 1, NULL, 'A1', 'test-101-1', 'test', true, 'test'),
    (101, 2, NULL, 'A2', 'test-101-2', 'test', true, 'test'),
    (102, 1, NULL, 'B1', 'test-102-1', 'test', true, 'test');
INSERT INTO public.board (tenant_id, branch_id, rqst_no, title, cont, rqst_id, created_by)
VALUES (101, 1, 'same', 'A1', 'body', 'author', 'author'),
       (101, 2, 'same', 'A2', 'body', 'author', 'author'),
       (102, 1, 'same', 'B1', 'body', 'author', 'author');
DO $$
BEGIN
    UPDATE public.board SET title = 'Changed'
    WHERE tenant_id = 101 AND branch_id = 1 AND rqst_no = 'same';
    IF NOT EXISTS (SELECT 1 FROM public.board WHERE tenant_id = 101 AND branch_id = 2 AND title = 'A2')
       OR NOT EXISTS (SELECT 1 FROM public.board WHERE tenant_id = 102 AND branch_id = 1 AND title = 'B1') THEN
        RAISE EXCEPTION 'Board scopes are not independent';
    END IF;
    INSERT INTO public.board (tenant_id, branch_id, rqst_no, title, cont, rqst_id, created_by)
    VALUES (102, 2, 'without-corp', 'test', 'body', 'author', 'author');
    IF NOT EXISTS (SELECT 1 FROM public.board WHERE tenant_id = 102 AND branch_id = 2 AND rqst_no = 'without-corp') THEN
        RAISE EXCEPTION 'Board row unexpectedly requires a com_corp reference';
    END IF;
    BEGIN
        UPDATE public.board SET is_deleted = true
        WHERE tenant_id = 101 AND branch_id = 1 AND rqst_no = 'same';
        RAISE EXCEPTION 'Deletion without metadata accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    UPDATE public.board SET is_deleted = true, deleted_at = now(), deleted_by = 'author',
                            updated_at = now(), updated_by = 'author'
    WHERE tenant_id = 101 AND branch_id = 1 AND rqst_no = 'same';
END;
$$;
ROLLBACK;
