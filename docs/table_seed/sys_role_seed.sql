INSERT INTO public.sys_role (
    tenant_id, branch_id, role_id, role_name, sort_order, is_active, description, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by
) VALUES
    (1, 1, 'ADMIN', '관리자', 1, true, '전체 시스템 접근 권한', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'USER', '일반사용자', 2, true, '기본 조회 권한', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL),
    (1, 1, 'GA_APPROVER', '총무담당자(결재용)', 10, true, '총무 관련 화면의 수정 권한', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', false, NULL, NULL);
