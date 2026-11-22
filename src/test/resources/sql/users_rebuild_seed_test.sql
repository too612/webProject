-- Run only against an empty, disposable database with tenant, sys_user and sys_terms DDL installed.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO public.com_corp (tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, is_active, created_by)
VALUES
    (1, 1, NULL, 'A1', 'test-1-1', 'test', true, 'test'),
    (1, 2, NULL, 'A2', 'test-1-2', 'test', true, 'test');
COMMIT;

SELECT setval(pg_get_serial_sequence('public.sys_user', 'user_seq'), 100, true);
\set tenant_id 1
\set branch_id 2
\set source_timezone Asia/Seoul
\set source_utc_offset_minutes 540
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.sys_user) <> 3
       OR EXISTS (
           SELECT 1 FROM public.sys_user
           WHERE (tenant_id, branch_id) <> (1, 1)
              OR is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
              OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
              OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
       ) OR NOT EXISTS (
           SELECT 1 FROM public.sys_user WHERE (tenant_id, branch_id, user_seq) = (1, 1, 2)
             AND created_at = timestamptz '2026-02-26 03:23:48.425234+00'
             AND updated_at = timestamptz '2026-07-26 06:25:19.131167+00'
       ) THEN
        RAISE EXCEPTION 'User baseline scope or audit initialization is invalid';
    END IF;
    IF nextval(pg_get_serial_sequence('public.sys_user', 'user_seq')) <> 101 THEN
        RAISE EXCEPTION 'User seed sequence moved backwards';
    END IF;
END;
$$;

\set tenant_id 1
\set branch_id 1
\set source_creators '{"1":"test","2":"test","3":"test","6":"test","7":"test","8":"test","9":"test","10":"test","11":"test","12":"test"}'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_terms_policy_seed.sql'
\ir '..\\..\\..\\..\\docs\\table_seed\\sys_user_terms_consent_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.sys_terms_policy) <> 4
       OR (SELECT count(*) FROM public.sys_user_terms_consent) <> 10
       OR NOT EXISTS (
           SELECT 1 FROM public.sys_user_terms_consent
           WHERE consent_id = 1 AND policy_snapshot_at IS NOT NULL
             AND agreed_at = timestamptz '2026-07-26 05:55:01.781043+00'
       ) THEN
        RAISE EXCEPTION 'Terms or consent baseline was not migrated to the scoped tables';
    END IF;
END;
$$;
