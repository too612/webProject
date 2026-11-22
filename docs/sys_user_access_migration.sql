-- Stop account writes and back up the database before applying this one-time migration.
-- Legacy inactive accounts with a lock timestamp require explicit review before migration:
-- status='I' cannot distinguish a temporary lock from administrative deactivation.
BEGIN;
LOCK TABLE public.sys_user IN ACCESS EXCLUSIVE MODE;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.sys_user WHERE status = 'I' AND lock_expires_at IS NOT NULL AND NOT is_deleted) THEN
        RAISE EXCEPTION 'Review legacy inactive/locked accounts before migration';
    END IF;
END $$;
ALTER TABLE public.sys_user
    ADD COLUMN use_yn char(1) NOT NULL DEFAULT 'N',
    ADD COLUMN erp_yn char(1) NOT NULL DEFAULT 'N',
    ADD COLUMN community_yn char(1) NOT NULL DEFAULT 'N',
    ADD COLUMN mypage_yn char(1) NOT NULL DEFAULT 'N',
    ADD COLUMN system_yn char(1) NOT NULL DEFAULT 'N',
    ADD CONSTRAINT ck_sys_user_access_flags CHECK (
        use_yn IN ('Y', 'N') AND erp_yn IN ('Y', 'N') AND community_yn IN ('Y', 'N')
        AND mypage_yn IN ('Y', 'N') AND system_yn IN ('Y', 'N')
    );
UPDATE public.sys_user SET use_yn = 'Y' WHERE status = 'A' AND NOT is_deleted;
COMMIT;
