INSERT INTO public.sys_role (
    tenant_id, branch_id, role_id, role_name, sort_order, is_active, description, reg_user,
    parent_role_id, is_permission_admin, can_assign_children
) VALUES
    (1, 1, 'R_ADM_001', '중앙 권한관리자', 1, true, '사업장 권한 설정·수정·회수; 업무 권한은 별도 부여', 'system', NULL, true, false),
    (1, 1, 'R_USER_001', '일반사용자', 2, true, '기본 조회 역할 예시', 'system', NULL, false, false),
    (1, 1, 'R_GEN_001', '총무담당자', 10, true, '직계 하위 역할의 신규 부여만 위임', 'system', NULL, false, true),
    (1, 1, 'R_GEN_002', '차량담당자', 11, true, '상위 역할의 프로그램 권한은 상속하지 않음', 'system', 'R_GEN_001', false, false);
