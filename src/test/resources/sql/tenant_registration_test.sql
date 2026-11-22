-- Run only against an empty, disposable database after com_corp.sql is installed.
BEGIN;

INSERT INTO public.com_corp (
    tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, created_by
)
VALUES
    (1, 1, 'www.church.co.kr', 'Church A', 'test-1-1', 'Test', 'test'),
    (1, 2, 'www.churchbyosan.co.kr', 'Church A Branch', 'test-1-2', 'Test', 'test'),
    (2, 1, 'www.build.co.kr', 'Build', 'test-2-1', 'Test', 'test'),
    (3, 1, 'www.test.co.kr', 'Test', 'test-3-1', 'Test', 'test');

DO $$
BEGIN
    IF (SELECT count(*) FROM public.com_corp
        WHERE (tenant_id, branch_id, domain_name) IN (
            (1, 1, 'www.church.co.kr'),
            (1, 2, 'www.churchbyosan.co.kr'),
            (2, 1, 'www.build.co.kr'),
            (3, 1, 'www.test.co.kr')
        )) <> 4 THEN
        RAISE EXCEPTION 'Domain-to-scope mappings were not stored';
    END IF;

    BEGIN
        INSERT INTO public.com_corp (
            tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, created_by
        ) VALUES (1, 1, 'www.other.example', 'Duplicate scope', 'test-dup-scope', 'Test', 'test');
        RAISE EXCEPTION 'Duplicate tenant and branch scope was accepted';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;

    BEGIN
        INSERT INTO public.com_corp (
            tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, created_by
        ) VALUES (4, 1, 'www.church.co.kr', 'Duplicate domain', 'test-dup-domain', 'Test', 'test');
        RAISE EXCEPTION 'Duplicate domain was accepted';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;

    BEGIN
        INSERT INTO public.com_corp (
            tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, created_by
        ) VALUES (4, 1, 'www.Invalid.example', 'Invalid domain', 'test-invalid-domain', 'Test', 'test');
        RAISE EXCEPTION 'Non-normalized domain was accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;

    BEGIN
        UPDATE public.com_corp
           SET is_deleted = true
         WHERE tenant_id = 1 AND branch_id = 1;
        RAISE EXCEPTION 'Incomplete deletion metadata was accepted';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
END;
$$;

ROLLBACK;
