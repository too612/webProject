-- Run only against an empty, disposable database with com_corp and scoped consent DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (101, 1, NULL, 'A1', 'test-101-1', 'test', true, 'test'),
    (101, 2, NULL, 'A2', 'test-101-2', 'test', true, 'test');
INSERT INTO public.sys_user (tenant_id, branch_id, user_seq, user_id, password_hash, user_name, email, created_by)
VALUES (101, 1, 42, 'test-user', 'test-hash', 'User', 'test@example.test', 'fixture');
INSERT INTO public.sys_terms_policy (
    tenant_id, branch_id, terms_id, terms_type, terms_version, title, content, is_required, effective_from, created_by
) VALUES (101, 1, 42, 'TERMS', 'v1', 'Title', 'Text', true, '2020-01-01 00:00+00', 'fixture');
INSERT INTO public.sys_user_terms_consent (
    tenant_id, branch_id, consent_id, user_seq, terms_type, terms_version, is_required, is_agreed, agreed_at,
    consent_source, consent_ip, user_agent, revoked_at, created_by, created_at
) VALUES (101, 1, 42, 42, 'TERMS', 'v1', true, true, '2020-01-02 00:00+00',
          'SIGNUP', '127.0.0.1', 'test-agent', '2020-01-03 00:00+00', 'fixture', '2020-01-02 00:00+00');

DO $$
BEGIN
    BEGIN
        INSERT INTO public.sys_user_terms_consent (
            tenant_id, branch_id, user_seq, terms_type, terms_version, is_agreed, agreed_at, consent_source, created_by
        ) VALUES (101, 2, 42, 'TERMS', 'v1', true, now(), 'SIGNUP', 'test');
        RAISE EXCEPTION 'Cross-branch user or policy reference was accepted';
    EXCEPTION WHEN foreign_key_violation THEN NULL;
    END;
END;
$$;

UPDATE public.sys_terms_policy SET content = 'New text'
WHERE tenant_id = 101 AND branch_id = 1 AND terms_id = 42;
DO $$
DECLARE
    new_consent_id bigint;
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM public.sys_user_terms_consent
        WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = 42 AND policy_content = 'Text'
    ) THEN
        RAISE EXCEPTION 'Saved consent policy snapshot changed';
    END IF;
    BEGIN
        UPDATE public.sys_user_terms_consent SET policy_content = 'Tampered'
        WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = 42;
        RAISE EXCEPTION 'Consent policy snapshot was changed';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    BEGIN
        UPDATE public.sys_user_terms_consent SET is_agreed = false
        WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = 42;
        RAISE EXCEPTION 'Consent evidence was changed';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    BEGIN
        UPDATE public.sys_user_terms_consent SET revoked_at = NULL
        WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = 42;
        RAISE EXCEPTION 'Consent revocation was erased';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    INSERT INTO public.sys_user_terms_consent (
        tenant_id, branch_id, user_seq, terms_type, terms_version, is_required, is_agreed,
        agreed_at, consent_source, created_by
    ) VALUES (101, 1, 42, 'TERMS', 'v1', true, true, now(), 'MYPAGE', 'test')
    RETURNING consent_id INTO new_consent_id;
    UPDATE public.sys_user_terms_consent
    SET revoked_at = now(), updated_by = 'test', updated_at = now()
    WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = new_consent_id;
    UPDATE public.sys_user_terms_consent
    SET is_deleted = true, deleted_at = now(), deleted_by = 'test', updated_at = now()
    WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = new_consent_id;
    IF NOT EXISTS (
        SELECT 1 FROM public.sys_user_terms_consent
        WHERE tenant_id = 101 AND branch_id = 1 AND consent_id = new_consent_id
          AND revoked_at IS NOT NULL AND is_deleted AND policy_content = 'New text'
    ) THEN
        RAISE EXCEPTION 'Consent revocation or soft deletion failed';
    END IF;
END;
$$;

ROLLBACK;
