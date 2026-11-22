INSERT INTO public.com_chat_knowledge (
    tenant_id, branch_id, knowledge_id, intent_code, keywords, answer_template, priority, menu_path, suggestions, remark, use_yn, sort_order, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip, is_deleted, deleted_at, deleted_by, created_by, created_at, created_ip, updated_by, updated_at, updated_ip
) VALUES
    (1, 1, 31, 'WORSHIP_TIME', '예배시간,예배,새벽예배,새벽기도,새벽기도회,새벽회,주일예배,주일낮예배,주일저녁예배,수요예배,금요예배,금요심야,몇 시,몇시,시간표', '다사랑교회 예배시간입니다.
NULL
자세한 내용은 예배시간 페이지를 참고해 주세요.', 0, '/worship/time', '오시는 길,담임목사 소개,공지사항', NULL, 'Y', 1, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 32, 'LOCATION', '오시는길,오시는 길,가는길,가는 길,가는 방법,어떻게 가야,위치,주소,교회 주소,지도,교통,전화번호,교회 전화,연락처', '다사랑교회는 NULL에 있습니다.
전화: NULL
네이버/카카오 지도에서 "다사랑교회"를 검색하시면 바로 안내됩니다.', 10, '/about/location', '예배시간,새가족 등록,담임목사 소개', NULL, 'Y', 2, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 33, 'PASTOR', '담임목사,목사,목회자,담임,목사님', '담임목사님은 NULL 목사님이십니다.
NULL', 20, '/about/pastor', '교회소개,예배시간,공지사항', NULL, 'Y', 3, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 34, 'CHURCH_INTRO', '교회소개,소개,연혁,역사,비전,교회 연혁', 'NULL', 30, '/about/history', '담임목사 소개,예배시간,새가족 등록', NULL, 'Y', 4, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 35, 'NOTICE', '공지,공지사항,새소식,알림,소식', '최근 공지사항입니다.
NULL', 40, '/news/notice', '주보,예배시간,갤러리', NULL, 'Y', 5, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 36, 'BULLETIN', '주보,주보지', '최근 주보입니다.
NULL', 50, '/news/bulletin', '공지사항,예배시간', NULL, 'Y', 6, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 37, 'GALLERY', '앨범,갤러리,사진,포토,다사랑앨범', '다사랑앨범의 최근 소식입니다.
NULL', 60, '/news/gallery', '공지사항,예배시간', NULL, 'Y', 7, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 38, 'SERVICE_GROUP', '부서,모임,셀,셀그룹,사역,사역팀,섬김', 'NULL', 70, '/training/servicegroup', '새가족 등록,예배시간', NULL, 'Y', 8, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 39, 'NEW_BELIEVER', '새가족,등록,환영,처음,첫 방문,처음오셨나요', '새가족 여러분을 주님의 이름으로 환영합니다.
NULL
새가족 등록은 새가족등록 페이지에서 진행하실 수 있습니다.', 80, '/news/nextsteps', '예배시간,오시는 길,담임목사 소개', NULL, 'Y', 9, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 40, 'COURSE', '교육,프로그램,과정,훈련,양육,제자', 'NULL', 90, '/training/course', '예배시간,새가족 등록', NULL, 'Y', 10, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 41, 'COUNSEL', '상담,문의,도움,연락,전화,문의처', '교회 연락처는 NULL입니다.
상담이 필요하시면 상담 문의를 남겨 주시면 담당자가 도와드리겠습니다.', 100, '/news/qna', '오시는 길,예배시간', NULL, 'Y', 11, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 42, 'SERMON_SEARCH', '설교,말씀,찾아줘,찾아주,주제,묵상,설교검색,영상', 'NULL', 55, '/worship/sermons', '예배시간,공지사항,오시는 길', NULL, 'Y', 12, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 43, 'CELL_GROUP', '셀,셀가족,셀모임,셀그룹', 'NULL', 65, '/training/cellgroup', '부서 안내,새가족 등록,예배시간', NULL, 'Y', 13, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 44, 'PERSONNEL_COUNT', '장로,권사,집사,안수집사,인원,몇명,몇 명,직분', 'NULL', 105, '/about/people', '예배시간,오시는 길', NULL, 'Y', 14, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 45, 'CONTRIBUTION', '온라인헌금,헌금,헌금계좌,헌금방법,송금', '온라인헌금 안내입니다.
NULL', 110, '/about/contribution', '예배시간,오시는 길', NULL, 'Y', 15, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 46, 'EVENT_CALENDAR', '행사달력,행사일정,교회일정,일정,행사', '교회 행사 일정입니다.
NULL', 120, '/news/eventcalendar', '공지사항,예배시간', NULL, 'Y', 17, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 47, 'LIVE', '온라인예배,온라인 예배,라이브,실시간예배,실시간 예배', '온라인 예배 안내입니다.
NULL', 125, '/worship/live', '예배시간,설교정보', NULL, 'Y', 18, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 48, 'CHILDREN', '주일학교,어린이예배,어린이소식,다음세대 어린이', '주일학교 최근 소식입니다.
NULL', 130, '/nextgen/school', '예배시간,다음세대', NULL, 'Y', 19, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 49, 'YOUTH', '중고등부,청년부,청소년부,청년 소식', '중고등부·청년부 최근 소식입니다.
NULL', 135, '/nextgen/youth', '예배시간,다음세대', NULL, 'Y', 20, 'SYSTEM', '2026-09-20 17:24:50.708899+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 88, 'FAMILY_NEWS', '경조사,결혼,장례,부고,출산,돌잔치', '최근 경조사 소식입니다.
NULL', 140, '/community/saint/family', '공지사항,예배시간', NULL, 'Y', 21, 'SYSTEM', '2026-09-20 17:33:53.610831+09', NULL, NULL, NULL, NULL, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0');
