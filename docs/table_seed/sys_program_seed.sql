INSERT INTO public.sys_program (
    tenant_id, branch_id, program_id, program_name, category_code, route_path, open_status_code, is_active, sort_order, parent_program_id, description, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by
) VALUES
    (1, 1, 'PROGRAM_HOME', '홈', '010001', '/home', 'ACTIVE', true, 1, NULL, '홈 화면', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'PROGRAM_USER', '사용자관리', '010002', '/system/user', 'ACTIVE', true, 2, NULL, '사용자 관리 화면', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'PROGRAM_ROLE', '권한관리', '010003', '/system/role', 'ACTIVE', true, 3, NULL, '권한 관리 화면', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'PROGRAM_REPORT', '보고서', '010004', '/report', 'DEVELOPMENT', true, 4, NULL, '보고서 화면', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL);
