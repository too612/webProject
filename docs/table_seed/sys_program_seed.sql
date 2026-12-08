INSERT INTO public.sys_program (
    tenant_id, branch_id, program_id, program_name, category_code, route_path,
    open_status_code, is_active, sort_order, description, reg_user
) VALUES
    (1, 1, 'PROGRAM_HOME', '홈', '010001', '/home', 'ACTIVE', true, 1, '기존 공식 화면의 호환 프로그램', 'system'),
    (1, 1, 'PROGRAM_USER', '사용자관리', '010002', '/system/user', 'ACTIVE', true, 2, '사용자 관리 화면', 'system'),
    (1, 1, 'PROGRAM_ROLE', '권한관리', '010003', '/system/role', 'ACTIVE', true, 3, '권한 관리 화면', 'system'),
    (1, 1, 'PROGRAM_REPORT', '보고서', '010004', '/report', 'DEVELOPMENT', true, 4, '개발 중인 프로그램은 권한 판정에서 제외', 'system'),
    (1, 1, 'PROGRAM_PASTOR', '목회자 소개', '010001', '/about/pastor', 'ACTIVE', true, 5, '공개 조회와 인증 사용자 편집; 파일 경로가 아닌 URL', 'system'),
    (1, 1, 'PROGRAM_HISTORY', '연혁', '010001', '/about/history', 'ACTIVE', true, 6, NULL, 'system'),
    (1, 1, 'PROGRAM_WORSHIP_TIME', '예배시간', '010001', '/worship/time', 'ACTIVE', true, 7, NULL, 'system'),
    (1, 1, 'PROGRAM_SERMONS', '설교', '010001', '/worship/sermons', 'ACTIVE', true, 8, NULL, 'system'),
    (1, 1, 'PROGRAM_SCHOOL', '주일학교', '010001', '/nextgen/school', 'ACTIVE', true, 9, NULL, 'system'),
    (1, 1, 'PROGRAM_YOUTH', '청년부', '010001', '/nextgen/youth', 'ACTIVE', true, 10, NULL, 'system'),
    (1, 1, 'PROGRAM_NOTICE', '공지사항', '010001', '/news/notice', 'ACTIVE', true, 11, NULL, 'system'),
    (1, 1, 'PROGRAM_BULLETIN', '주보', '010001', '/news/bulletin', 'ACTIVE', true, 12, NULL, 'system'),
    (1, 1, 'PROGRAM_GALLERY', '앨범', '010001', '/news/gallery', 'ACTIVE', true, 13, NULL, 'system'),
    (1, 1, 'PROGRAM_EVENTCALENDAR', '행사달력', '010001', '/news/eventcalendar', 'ACTIVE', true, 14, NULL, 'system'),
    (1, 1, 'PROGRAM_MISSION', '선교', '010001', '/news/mission', 'ACTIVE', true, 15, NULL, 'system'),
    (1, 1, 'PROGRAM_MEMBER', '성도소식', '010001', '/news/member', 'ACTIVE', true, 16, NULL, 'system'),
    (1, 1, 'PROGRAM_BANNER', '배너', '010001', '/news/banner', 'ACTIVE', true, 17, NULL, 'system');
