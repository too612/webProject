INSERT INTO public.sys_role_program_permission (
    tenant_id, branch_id, role_id, program_id, can_read, can_write, can_update, can_delete, is_open, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by
) VALUES
    (1, 1, 'ADMIN', 'PROGRAM_HOME', true, true, true, true, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'ADMIN', 'PROGRAM_USER', true, true, true, true, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'ADMIN', 'PROGRAM_ROLE', true, true, true, true, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'ADMIN', 'PROGRAM_REPORT', true, true, true, true, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'USER', 'PROGRAM_HOME', true, false, false, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'USER', 'PROGRAM_USER', true, false, false, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'USER', 'PROGRAM_ROLE', true, false, false, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'USER', 'PROGRAM_REPORT', true, false, false, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'GA_APPROVER', 'PROGRAM_HOME', true, true, true, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'GA_APPROVER', 'PROGRAM_USER', true, true, true, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'GA_APPROVER', 'PROGRAM_ROLE', true, true, true, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'GA_APPROVER', 'PROGRAM_REPORT', true, true, true, false, true, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL);
