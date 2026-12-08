\set ON_ERROR_STOP on
BEGIN;
INSERT INTO public.sys_user (
    tenant_id, branch_id, user_seq, user_id, password_hash, user_name, email, phone, birth_date, gender, status, agree_terms, agree_privacy, agree_marketing, last_login_at, login_fail_count, lock_expires_at, postal_code, address_line1, address_line2, is_deleted, deleted_at, deleted_by, created_by, created_at, created_ip, updated_by, updated_at, updated_ip, employee_no
) VALUES
    (1, 1, 4, 'admin', '$2a$10$CwHzXsevJ.W2tJ72I1lfeeFE3qY4NeBPQsQKWi2YmlfAYJHKaabRS', '관리자', 'admin@master.com', '010-3279-5047', NULL, NULL, 'A', true, true, true, ('2026-11-03 01:57:39.534861')::timestamp AT TIME ZONE make_interval(mins => :'source_utc_offset_minutes'::integer), 0, (NULL)::timestamp AT TIME ZONE make_interval(mins => :'source_utc_offset_minutes'::integer), NULL, NULL, NULL, false, NULL, NULL, 'system', ('2026-08-08 19:33:03.240792')::timestamp AT TIME ZONE make_interval(mins => :'source_utc_offset_minutes'::integer), inet '0.0.0.0', 'system', ('2026-08-08 19:33:03.240792')::timestamp AT TIME ZONE make_interval(mins => :'source_utc_offset_minutes'::integer), inet '0.0.0.0', DEFAULT);

-- Load hrm_person_seed.sql first. New accounts remain inactive until their
-- placeholder IDs/emails and randomly generated passwords are replaced.
-- Explicit IDs start after the retained administrator; run seed_sequence_sync.sql.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.hrm_person
                   WHERE tenant_id = 1 AND branch_id = 1 AND NOT is_deleted) THEN
        RAISE EXCEPTION 'Person seed must be loaded before the user seed';
    END IF;
END $$;
INSERT INTO public.sys_user
    (tenant_id, branch_id, user_seq, user_id, password_hash, user_name, employee_no,
     email, phone, birth_date, gender, status, agree_terms, agree_privacy, agree_marketing,
     postal_code, address_line1, address_line2, created_by)
SELECT p.tenant_id, p.branch_id, 4 + row_number() OVER (ORDER BY p.employee_no),
       'person_' || p.employee_no,
       crypt(encode(gen_random_bytes(32), 'hex'), gen_salt('bf', 10)),
       p.name_ko, p.employee_no, 'person_' || p.employee_no || '@example.invalid',
       NULL, p.birth_date, CASE WHEN p.gender_code IN ('M', 'F') THEN p.gender_code END,
       'I', false, false, NULL, p.postal_code, p.address_line1, p.address_line2, 'system'
FROM public.hrm_person p
WHERE p.tenant_id = 1 AND p.branch_id = 1 AND NOT p.is_deleted;
COMMIT;
