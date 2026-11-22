-- Run only against an empty, disposable database with tenant and post DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (101, 1, NULL, 'A1', 'test-101-1', 'test', true, 'test'),
    (101, 2, NULL, 'A2', 'test-101-2', 'test', true, 'test');
COMMIT;

SELECT setval(pg_get_serial_sequence('public.com_post', 'post_id'), 100, true);
INSERT INTO public.com_post
    (tenant_id, branch_id, post_id, title, content_html, content_text, author_id, created_by)
VALUES (101, 1, 1, 'test', 'test', 'test', 'test', 'test');

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_post WHERE tenant_id = 101 AND branch_id = 1) <> 1
       OR EXISTS (
           SELECT 1 FROM public.com_post WHERE tenant_id = 101 AND branch_id = 1
           AND (created_by <> 'test' OR is_deleted OR deleted_by IS NOT NULL)
       ) THEN
        RAISE EXCEPTION 'Post fixture scope or audit initialization is invalid';
    END IF;
    IF nextval(pg_get_serial_sequence('public.com_post', 'post_id')) <> 101 THEN
        RAISE EXCEPTION 'Post sequence moved backwards';
    END IF;
    INSERT INTO public.com_post_revision
        (tenant_id, branch_id, post_id, revision_no, title, content_html, content_text, created_by)
    VALUES (101, 1, 1, 1, 'test', 'test', 'test', 'test');
    INSERT INTO public.com_post_ai_chunk
        (tenant_id, branch_id, post_id, chunk_no, chunk_text, created_by)
    VALUES (101, 1, 1, 1, 'test', 'test');
    BEGIN
        INSERT INTO public.com_post_revision
            (tenant_id, branch_id, post_id, revision_no, title, content_html, content_text, created_by)
        VALUES (101, 2, 1, 1, 'test', 'test', 'test', 'test');
        RAISE EXCEPTION 'Cross-branch post revision was accepted';
    EXCEPTION WHEN foreign_key_violation THEN NULL;
    END;
    BEGIN
        INSERT INTO public.com_post_ai_chunk
            (tenant_id, branch_id, post_id, chunk_no, chunk_text, created_by)
        VALUES (101, 2, 1, 1, 'test', 'test');
        RAISE EXCEPTION 'Cross-branch post chunk was accepted';
    EXCEPTION WHEN foreign_key_violation THEN NULL;
    END;
    BEGIN
        INSERT INTO public.com_post
            (tenant_id, branch_id, post_id, title, content_html, content_text, author_id, created_by)
        VALUES (101, 2, 1, 'test', 'test', 'test', 'test', 'test');
        RAISE EXCEPTION 'A source post ID was copied to another branch';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;
    BEGIN
        UPDATE public.com_post SET is_deleted = true
        WHERE tenant_id = 101 AND branch_id = 1 AND post_id = 1;
        RAISE EXCEPTION 'Deletion without verified metadata was accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
END;
$$;
