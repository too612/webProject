INSERT INTO public.sys_user_role (
    tenant_id, branch_id, user_id, role_id, is_primary, is_active, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by
) VALUES
    (1, 1, 'admin', 'R_ADM_001', true, true, 'system', CURRENT_TIMESTAMP, NULL, NULL, NULL, NULL, false, NULL, NULL),
    (1, 1, 'person_000028', 'R_GEN_001', true, true, 'system', CURRENT_TIMESTAMP, NULL, NULL, NULL, NULL, false, NULL, NULL);
