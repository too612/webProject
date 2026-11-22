INSERT INTO public.sys_user_role (
    tenant_id, branch_id, user_id, role_id, is_primary, is_active, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by
) VALUES
    (1, 1, 'admin', 'ADMIN', true, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL);
