# official 도메인 구조 가이드

## 기준 표준

`official/about/pastor`는 업무 기능의 역할 분리와 개발자 친화적인 작성 방식의 기준 구현이다.
신규 기능과 기존 기능의 구조 개선에 참고하되, 단일 프로필이라는 pastor의 업무 조건이나 현재 화면 모양까지 다른 업무에 그대로 적용하지 않는다.

## 표준 원칙

- 기능은 `domain/feature` 구조로 만든다.
- 역할별 하위 폴더(`controller`, `service`, `mapper`)를 만들지 않는다.
- 기능 단위 파일은 아래 형식을 따른다.
- 다른 대분류 도메인은 구조와 역할 분리를 참고하되, 화면·API 계약은 업무에 맞게 설계한다. 기준 기능을 그대로 복제하지 않는다.
- 프론트 기능 경로와 API, Controller, Service, Mapper, XML은 동일한 도메인/기능 이름으로 연결한다.
- 조회 SQL이 같더라도 기능 간 API/Service/Mapper를 공유하지 않고 각 기능의 XML에서 독립 관리한다. 다른 Mapper XML의 `<sql>` 조각을 `<include>`로 참조하지 말고 각 Mapper XML에 SQL을 직접 작성한다. 내용이 중복되더라도 파일 간 참조보다 각 Mapper의 독립성을 우선한다.
- Mapper Java는 XML 연결 인터페이스로 사용하며 SQL은 어노테이션에 작성하지 않는다.

### 선교 화면 조회 흐름

- `official/training/outreach` → `/api/official/training/outreach/getInfo` → `OutreachController` → `OutreachService` → `OutreachMapper.getInfo` → `mapper/official/training/outreach/OutreachMapper.xml`
- `official/news/mission` → `/api/official/news/mission/getInfo` → `MissionController` → `MissionService` → `MissionMapper.getInfo` → `mapper/official/news/mission/MissionMapper.xml`
- 두 조회 응답은 각각 `ApiResponse<OutreachDto[]>`, `ApiResponse<MissionDto[]>`이며 프론트에서 화면 모델로 변환한다.
- `MissionController`는 `@RestController`의 기본 bean 이름을 사용하고, `MissionService`는 `getInfo/setCreate/setUpdate/delRemove` 표준 업무 메서드명을 쓴다. `POST`·`PUT`(기본 경로), `DELETE /{id}` URL은 기존 계약을 유지한다.
- 조회 Mapper는 `TenantScope`를 직접 받고 XML은 `#{ctxTenantId}`, `#{ctxBranchId}`를 사용한다. 쓰기 3종은 화면 계약만 유지한 `SELECT 1` placeholder이며 실제 저장 로직은 아직 구현하지 않았다. 업무 실패는 `IllegalStateException`으로 던지고 전역 핸들러가 500과 고정 메시지로 응답한다.
- 프론트 [선교지소식 API](../../../frontend/src/official/news/mission/missionApi.ts)는 응답 형식을 검증하고 [화면 모델](../../../frontend/src/official/news/mission/missionModel.ts)의 `toMissionarySummary`로 표시 데이터를 만든다. [Hook](../../../frontend/src/official/news/mission/missionHook.ts)은 최신 요청만 반영하고 조회 실패 시 재시도를 제공하며, 화면은 오류가 있으면 본문 대신 오류와 `다시 시도`만 표시한다.
- 기존 `/api/official/missionaries` API와 `official/missionary` 백엔드는 제거했다.
- 두 XML은 도메인에서 결정한 같은 기관·사업장의 인사(`hrm_person`)·발령(`hrm_person_assignment`)·국가(`sys_country`) JOIN을 각각 독립 관리한다. 응답의 `city`, `region`은 실제 파견 지역을 관리하지 않으므로 NULL이다.
- 삭제되지 않은 본직 선교사 파견(`105-030`, 발령 직급 `102-060`) 중 시작일이 오늘 이하, 종료일이 없거나 오늘 이상인 발령을 대상으로 한다. 인물별 발령일 → 처리순서 → 등록시각(`created_at`) → 발령키 내림차순으로 최신 한 건을 선택한다. 인사 재직코드 `101-010`이고 퇴직일이 없거나 오늘 이후인 인물, 삭제되지 않은 활성 국가(`is_active`)만 표시한다.
- 이는 **현재 유효한 파견 중 최신 한 건**이며 전체 최신 발령(면직·휴직 등)을 해석하는 조회가 아니다. 종료 발령과 복수 국가 동시 파견 이력은 표시하지 않는다. 파견 종료 시 종료일 및 인사 재직 상태를 올바르게 관리해야 한다.
- 국가의 `map_latitude`, `map_longitude`는 WGS84 십진수 지도 대표 좌표이며 수도나 실제 사역지를 뜻하지 않는다. 같은 국가의 선교사는 하나의 좌표 그룹에 묶인다. 좌표가 없는 인물도 목록에는 유지하고 지도에서 제외되었음을 안내한다. 비활성 국가는 조회에서 제외하며 이전 국가로 되돌아가 표시하지 않는다.
- 회귀 검증: 루트에서 `.\gradlew.bat test --tests "com.main.app.official.MissionDomainFlowTest"`, 프론트 폴더에서 `node --test tests\official-mission-api.test.mjs`를 실행한다.

### 국가 대표 좌표와 DB 재생성

- 신규 선교 조회의 [국가 DDL](../../table/sys_country.sql)에 선택적 대표 좌표와 위도(-90~90), 경도(-180~180), 두 좌표의 쌍 입력 제약을 둔다. 현재 소스에는 기존 `sys_country_code`를 조회하는 국가 관리·선택 API가 확인되지 않는다.
- [기존 국가 seed](../../table_seed/sys_country_code_seed.sql)는 국가/영토 **200개 고유 코드**와 좌표를 유지한다. 신규 조회 배포 전에는 필요한 코드·이름·활성 값·좌표를 검증한 기관·사업장의 `sys_country`에 준비해야 한다. 이 seed를 신규 테이블용 이관 SQL로 해석하지 않는다.
- 대표 좌표 출처는 [Google Public Data countries.csv](https://developers.google.com/public-data/docs/canonical/countries_csv)이다. 누락된 AX, BQ, SS는 GeoNames 국가/영토 레코드 [661882](https://www.geonames.org/661882/), [7626844](https://www.geonames.org/7626844/), [7909807](https://www.geonames.org/7909807/)를 사용한다. 2026-10-05 확인 자료이며 CC BY 4.0 출처를 seed와 공개 지도에 표시한다. 수학적 중심 또는 최신 국경/영토의 정확성을 보장하지 않는 현황 표시용 지점이다.
- 좌표를 지도 조회 때마다 외부 API로 검색하지 않는다. 새 국가를 등록할 때만 출처와 좌표를 검증하고 두 값을 함께 저장한다.
- 기존 국가 테이블의 재생성/DROP은 이번 전환에 포함하지 않는다. 신규 인사·국가의 데이터 준비와 구 테이블 보존은 [인사 업무 배포 전 준비](../core/tenant-data-policy.md#인사-업무-배포-전-준비)를 따른다. 폐기된 국가 FK 복구 스크립트를 배포 절차로 사용하지 않는다.
- 프론트 폴더에서 `node --test tests\mission-country-sql.test.mjs`로 전체 기준 좌표와 두 SQL의 동일성을 검증한다. 실제 PostgreSQL 검증은 **별도 폐기 가능한 DB**에 연결하도록 `MISSION_SQL_TEST_PSQL`(psql 실행파일 절대경로)과 `PGHOST`, `PGPORT`, `PGUSER`, `PGDATABASE`를 설정한 후 같은 명령을 실행한다. 지정하지 않으면 DB 실행 테스트는 명시적으로 skip된다. 테스트는 트랜잭션 내 전용 스키마에서 실제 신규 DDL, 기준 좌표를 이용한 5명 fixture, 최신/동일일 발령 순서, 종료일 경계, 퇴직, 비활성 국가, 좌표 누락과 학력의 국가 참조를 검증하고 롤백한다.
- 전체 인사 seed와 별개로 최소 인사 fixture를 사용한다. 기존 `hrm_person_seed.sql`의 날짜 리터럴 이상은 이번 작업 범위에서 수정하지 않는다.

### 공식 홈 조회 흐름

- `official/index` → `/api/official/index` → `OfficialIndexController.getInfo` → `OfficialIndexService.getInfo` → `OfficialIndexMapper`의 5개 조회 → `mapper/official/index/OfficialIndexMapper.xml`
- 한 번 확인한 요청 범위를 5개 SQL에 동일하게 전달한다. Mapper Java는 `TenantScope`를 직접 받고 XML은 `#{ctxTenantId}`, `#{ctxBranchId}`를 사용한다.
- 프론트 [공식 홈 API](../../../frontend/src/official/index/officialIndexApi.ts)는 `ApiResponse.success`와 응답 형식을 함께 검증하고, 형식이 다르면 빈 화면으로 숨기지 않고 오류를 던진다. [Hook](../../../frontend/src/official/index/officialIndexHook.ts)은 최신 요청만 반영하며 조회 실패 시 섹션을 빈 값으로 유지하고 오류와 재시도를 제공한다.
- 홈 팝업의 DB/API 계약과 팝업 패널은 별도 계약으로 유지한다. 아래 `공식 홈 공지 팝업` 기준을 따른다.
- 검증: 프론트 폴더에서 `npm run build`, `node --test tests\official-popup.test.mjs`; 루트에서 `.\gradlew.bat test --tests "com.main.app.common.auth.AccountMapperDatabaseTest"`.

### 행사달력 조회/편집 흐름

- `official/news/eventcalendar` → `/api/official/news/eventcalendar/getList`·`getCategoryList`·`setCreate`·`setUpdate/{eventKey}`·`delRemove/{eventKey}` → `EventCalendarController` → `EventCalendarService` → `EventCalendarMapper` → `mapper/official/news/eventcalendar/EventCalendarMapper.xml`
- 일정과 구분값을 각각 조회하므로 `getInfo` 단일 조회로 합치지 않고 기존 URL을 유지한다. Mapper는 여러 파라미터를 받는 메서드이므로 `@Param("scope")`로 `TenantScope`를 전달하고 XML은 `#{scope.tenantId}`, `#{scope.branchId}`로 범위를 확인한다.
- 프론트 [행사달력 API](../../../frontend/src/official/news/eventcalendar/eventcalendarApi.ts)는 `ApiResponse.success`와 배열 형식을 [모델](../../../frontend/src/official/news/eventcalendar/eventcalendarModel.ts)의 `parseChurchEventList`·`parseChurchEventCategoryList`로 검증한다. 형식이 다르면 빈 달력으로 숨기지 않고 오류를 던진다.
- [Hook](../../../frontend/src/official/news/eventcalendar/eventcalendarHook.ts)은 최신 조회 요청만 반영하고 실패 시 기존 일정을 유지한다. 저장·삭제 실패는 화면 오류 표시와 다이얼로그 폼 유지를 위해 호출자에게 다시 던진다.
- 검증: 프론트 폴더에서 `npm run build`, `node --test tests\official-eventcalendar-api.test.mjs`.

### 뉴스 게시판 화면과 레거시 모듈

- 공지·주보·갤러리·배너·성도소식 화면은 공통 [`common/article`](../../../frontend/src/common/article)의 `ArticleList`/`ArticleView`/`ArticleWrite`와 `/api/common/article` 계약을 사용한다. 행사달력과 선교지소식만 `official/news` 전용 API를 쓴다.
- 공통 [ArticleApi](../../../frontend/src/common/article/ArticleApi.ts)는 목록·상세·저장·삭제·비밀번호 확인·배너 응답의 `success`와 `data` 형식을 확인한다. 빈 응답을 정상으로 감추지 않고 `ArticleList`/`ArticleView`가 오류 문구와 `다시 시도`를 표시하며, 저장·삭제 실패는 화면 오류 문구나 토스트로 알린다. 수정 화면은 기존 글 조회에 실패하면 `다시 시도`를 제공하고 저장을 막아 빈 폼으로 덮어쓰지 않는다. `getBanners`는 백엔드가 배열을 반환하므로 페이지 객체가 아닌 배열 형식으로 검증한다.
- `official/news/notice/noticeApi.ts`, `official/news/bulletin/bulletinApi.ts`, `official/news/banner/bannerApi.ts`·`bannerHook.ts`, `official/news/member/memberHook.ts`는 현재 화면에서 참조하지 않는 레거시 모듈이다. `bannerApi`가 호출하는 `/api/official/news/banner` 대응 백엔드는 없으며, 참조가 없다는 이유로 삭제하지 않는다.
- 갤러리·새가족안내 백엔드는 화면에서 호출하지 않는 `SELECT 1` 자리표시자다. 기존 URL·HTTP 방식·응답 메시지를 유지하고 Controller/Service 메서드명만 `getInfo/setCreate/setUpdate/delRemove` 표준을 따른다.
- 성도소식 홈 위젯은 공통 게시글 목록을 사용하며 조회 실패 시 오류와 재시도를 제공한다.
- 게시판형 화면(`notice`·`bulletin`·`banner`·`member`·`gallery`의 List/View/Write)은 공통 `ArticleList`/`ArticleView`의 조기 반환(`LoadingSpinner`·`ErrorMessage`) 패턴을 유지한다. 도메인 조회 화면처럼 블록 렌더링으로 바꾸지 않고, 화면별 조회 상태를 새로 만들지 않는다.
- 검증: 루트에서 `.\gradlew.bat test --tests "com.main.app.official.NewsPlaceholderDomainTest"`, 프론트 폴더에서 `npm run build`, `node --test tests\common-article-api.test.mjs`.

### 예배·양육 화면 조회 흐름

- 차세대 주일학교·중고등부 화면의 부서 소개는 `/api/official/nextgen/{school|youth}/department`에서 요청 기관·사업장의 현재 유효한 확정 조직개편을 조회한다. `공동체조직`(2레벨) → `차세대공동체`(3레벨) → 각각 `어린이공동체`·`청소년공동체`(4레벨)의 사용 중인 직속 관계만 대상으로 한다. 담당교역자는 해당 부서의 부서장 이름이며, 학생은 해당 부서코드의 미삭제 인력 중 부서장을 제외한 인원 수만 공개한다. 재직 상태와 하위 부서는 인원에 반영하지 않으며 학생 실명은 응답하지 않는다. 부서 미등록과 조회 오류를 구분하고 오류는 재시도할 수 있다. 교육지침·예배안내는 기존 정적 콘텐츠를 유지한다.
- 두 차세대 화면은 갤러리 다음, 교육지침 앞에 예배·부서 요약을 표시하고 학생 수의 실제 집계 기준을 설명한다. 상단 제목·표어는 콘텐츠 높이에 맞게 늘어나며 미등록 SNS 주소(`#` 또는 빈 값)는 링크로 표시하지 않는다. 정적 교육지침과 예배안내에는 최신 정보 확인 안내를 표시한다. 운영자가 연도·교육지침·표어·예배 시간·장소·대상 및 SNS 주소를 확인한 뒤 각각 [학교 모델](../../../frontend/src/official/nextgen/school/schoolModel.ts)과 [청소년 모델](../../../frontend/src/official/nextgen/youth/youthModel.ts)을 수정하고 프론트 빌드·배포한다. 화면에서 직접 편집하거나 자동 갱신하는 기능은 없다.
- 차세대 부서 조회 검증은 루트에서 `.\gradlew.bat test --tests "com.main.app.official.nextgen.NextgenDepartmentMapperTest"`, 프론트 폴더에서 `node --test tests\nextgen-department.ui.test.mjs`를 실행한다. 조직·인원 fixture 통합 테스트는 별도 검증 DB의 `TENANT_TEST_JDBC_URL`·`TENANT_TEST_DB_USER`·`TENANT_TEST_DB_PASSWORD`가 없으면 건너뛴다.
- `official/worship/live` → `/api/official/worship/live?category=...`·`/stream` → `LiveController` → `LiveService`(YouTube 조회, 실패 시 `LiveMapper` 폴백) 구조를 유지한다.
- `official/worship/time` → `/api/official/worship/time/getInfo`·`setCreate`·`setUpdate`·`delRemove` → `TimeController` → `TimeService` → `TimeMapper`.
- `official/training/servicegroup`·`cellgroup` → `/api/official/training/{기능}` → 각 Controller → Service → Mapper 조회 흐름을 유지한다. `course` 화면은 정적 안내를 표시하며 기존 조회 API를 호출하지 않는다.
- 셀·부서 목록과 선택 상태는 [cellGroupPageView](../../../frontend/src/official/training/cellgroup/cellGroupPageView.tsx)·[serviceGroupPageView](../../../frontend/src/official/training/servicegroup/serviceGroupPageView.tsx)가 담당하고, 상세 팝업의 제목·갤러리·소개·구성원은 [cellGroupPageWrite](../../../frontend/src/official/training/cellgroup/cellGroupPageWrite.tsx)·[serviceGroupPageWrite](../../../frontend/src/official/training/servicegroup/serviceGroupPageWrite.tsx)로 분리한다. 이 두 `PageWrite`는 요청한 명칭을 사용하는 읽기 전용 상세 컴포넌트이며 저장·편집 화면이 아니다. [공식 라우트](../../../frontend/src/router/OfficialRoutes.tsx)는 `PageView`를 로드하고 기존 `/training/cellgroup`·`/training/servicegroup` URL과 모달 열기·닫기 흐름을 유지한다. 별도 쓰기 URL을 만들지 않는다.
- `TimeController.getTimeItems`, `LiveController.getLiveItems`·`getLiveStreamStatus`처럼 조회 결과가 목록·상태인 경우 Controller·Service 메서드는 업무 의미가 드러나는 이름을 유지하고, 표준 `getInfo/setCreate/setUpdate/delRemove`는 일반 CRUD 경계에 적용한다. URL·HTTP 방식은 기존 계약을 유지한다.
- 프론트 [온라인 예배 API](../../../frontend/src/official/worship/live/liveApi.ts)·[예배시간 API](../../../frontend/src/official/worship/time/worshipTimeApi.ts)는 `ApiResponse.success`를 확인하고 [모델](../../../frontend/src/official/worship/live/liveModel.ts)의 `parseLiveItems`·`parseLiveStreamStatus`·`parseWorshipTimeItems`와 기존 형식 검증 함수로 응답을 확인한다. 형식이 다르면 빈 화면으로 감추지 않고 오류를 던진다.
- 섬기는공동체·셀가족공동체의 미등록(`data: null`)은 기본 안내 콘텐츠로 표시하고, 업무 실패·형식 오류는 오류 메시지와 `다시 시도`로 구분한다. 조회 화면의 Hook은 최초 조회 전 `loading=true`로 시작하고, `useServiceGroupContent`·`useCellGroupContent`·`useWorshipTimeItems`는 요청 번호로 최신 응답만 반영한다. 예배시간 Hook은 저장·삭제 요청에도 같은 번호를 사용해 이전 조회 응답이 목록을 되돌리지 않게 하고, 이전 저장·삭제 실패가 화면 오류를 덮어쓰지 않게 한다.
- 섬기는공동체 상세 팝업은 API DTO의 부서·부서장·구성원 정보를 우선 표시한다. 등록된 부서 소개가 있으면 그대로 사용하고, 소개가 비었거나 SQL 기본값(`부서명 소개`)뿐이면 [화면 모델](../../../frontend/src/official/training/servicegroup/serviceGroupModel.ts)의 부서명 기반 일반 안내로 보완한다. 전도·정착·찬양·예배·기도·양육훈련·선교·복지·교육·차량·재생산·재정의 활동과 참여 안내를 제공하며, 새로운 부서에는 공통 섬김 안내를 표시한다. 보완 콘텐츠는 확정 운영 정보가 아니며 시간·장소·연락처·부서장 인사말·추가 인명을 임의로 만들지 않는다. 일반 안내임을 설명하는 별도 하단 문구는 표시하지 않는다. 부서장이 미등록이면 교회 사무실 문의를 안내한다.
- 섬기는공동체 조회는 요청 기관·사업장의 현재 유효한 확정 조직개편에서 `dept_level = 2`, `dept_nm = '사역국조직'`인 조직의 직속 3레벨 부서만 표시한다. 관계는 같은 조직개편의 `parent_dept_key = dept_key`로 확인하며, 다른 2레벨 조직과 4레벨 이하 팀은 제외한다. 기존 `D000002` 고정 조건은 사용하지 않는다.
- 섬기는공동체의 페이지 제목·설명은 `DetailPageShell`이 메뉴의 `menuName`·`menuSummary`로 표시하며, 본문은 3레벨 부서 목록부터 시작한다. 사역국조직은 조회 범위를 결정하는 상위 조직이지 별도 페이지 제목이 아니다. 기존 응답의 `headline`·`summary`·`parentDepartment*` 필드는 API 계약을 유지하되 페이지 소개나 상위 조직 안내로 추가 렌더링하지 않는다. 메뉴와 다른 API 문구를 내려주는 PC·모바일 회귀 테스트는 프론트 폴더에서 `node --test tests\servicegroup.ui.test.mjs`로 실행한다.
- 섬기는공동체 팝업은 고정 내비게이션(`header.header`)의 실제 하단을 측정하고 화면 크기·헤더 높이 변경을 반영해, 그 아래 동적 뷰포트(`100dvh`) 중앙에 정렬한다. 제목·닫기 영역은 유지하고 본문만 스크롤하며 모바일 안전 여백을 확보한다. UI 회귀 테스트는 PC·모바일 중앙 좌표, 가로·세로 화면 경계, 작은 높이로의 리사이즈, 내부 스크롤과 닫기를 검증한다.
- 셀가족공동체도 메뉴 기반 `DetailPageShell`의 제목·설명을 유지하며 API의 `headline`·`summary`를 본문에 중복 표시하지 않는다. 카드·상세는 조회된 소개·구성원·담당자·모임 안내를 표시한다. 구성원의 역할로 확인된 셀리더와 API의 담당 목회자·장로를 구분하며, 특정인의 인사말을 임의로 만들지 않는다. 코드별 예시 시간·장소·태그·키워드·모임 흐름, 같은 사진을 반복한 갤러리, 실제 접수 없이 토스트만 표시하는 신청 버튼은 렌더링하지 않는다.
- 셀가족공동체는 요청 기관·사업장의 현재 유효한 확정 조직개편에서 2레벨 `공동체조직`의 직속 3레벨 부서를 분류로 조회한다. `디렉터`·`차세대공동체`는 분류와 하위 전체를 제외한다. 나머지 분류(현재 남성공동체·여성공동체·청년공동체)의 직속 4레벨 부서가 개별 셀이다. 같은 기관·사업장·조직개편의 `parent_dept_key = dept_key` 관계를 사용하고, 모든 조직은 사용·미삭제 조건을 만족해야 한다. 미래·미확정·미사용·삭제된 조직개편은 선택하지 않는다. 부서 코드 목록을 조회 조건에 하드코딩하지 않는다.
- 조회 응답에는 독립적인 `categories: [{code, name}]`와 `groups`의 `categoryCode`·`categoryName`이 포함된다. 셀이 없는 공동체도 분류로 반환하며, 프론트 API는 분류 형식과 셀의 분류 연결을 검증한다. 기존 코드 기반 정적 분류·예시 자료는 레거시로 보존하지만 화면에서는 사용하지 않는다. 기존 SQL의 임의 모임 시간 문구도 생성하지 않으며 `meetingInfo`는 현재 `null`이다.
- 셀 이름은 `셀` 접미사를 중복하지 않고, 상세 선택은 코드나 제목이 아닌 조회 목록의 인덱스로 관리하여 코드 없는 동명 셀과 필터링된 셀도 구분한다. 공동체 선택은 DB 분류명·코드와 셀 건수를 사용하는 카드형 버튼으로 제공하며 PC는 4열, 모바일은 2열로 배치한다. 선택 상태는 `aria-pressed`와 테두리·체크 아이콘으로 표시하며, 키보드 조작과 빈 분류 선택을 지원한다. 카드·상세에도 소속 공동체를 표시한다.
- 셀 카드 이미지는 부서 카드와 동일하게 가로 직사각형(`16:9`) 영역을 `object-cover`로 여백 없이 채운다. 카드에서는 원본 비율에 따라 일부가 잘릴 수 있으며, 상세 갤러리는 `object-contain`으로 전체 사진을 유지한다. 셀 상세는 큰 갤러리를 상단에 두고, 아래에 소개·구성원과 담당자·모임 안내를 배치한다. 두 공동체 모두 하단 콘텐츠를 `ImageGallery`의 자식으로 전달하여 대표 사진·썸네일·하단 콘텐츠의 좌우 끝을 맞춘다. 상세 안내는 실제 가용 폭에 따라 2열/1열로 전환하여, PC에서도 화면 높이가 작아 사진 폭이 좁아지면 1열로 표시한다. 사진이 없거나 로드에 실패하면 안내와 하단 콘텐츠는 가용 폭을 사용한다. 대표 이미지 선택은 등록된 `imageUrl` → 선택적 `imageUrls`의 첫 사진 → 셀·부서명 기반 기존 정적 이미지 순서다. 조직 조회 코드가 바뀌어도 남A1·여A1 등의 대표 이미지가 다른 셀 사진으로 잘못 연결되지 않도록 이름을 사용하며, 셀의 레거시 `subtitle` 코드 폴백은 `deptCode`가 없는 이전 응답에만 적용한다.
- 두 공동체 상세는 공통 [ImageGallery](../../../frontend/src/common/ui/image-gallery.tsx)를 사용한다. 큰 대표 영역은 사진을 자르지 않고 가로·세로 중앙에 표시하며, 작은 썸네일을 클릭하면 선택한 사진으로 교체하고 대표 영역이 보이도록 스크롤한다. 이전·다음, 썸네일의 좌우/Home/End 키, 선택 표시(`aria-pressed`), 사진 순번을 제공한다. 중복 URL을 제거한 뒤 대표 이미지부터 최대 5장만 표시한다. 갤러리 전체는 대표 사진의 표시 폭을 기준으로 가운데 정렬하고, 썸네일 5칸과 사이 간격의 합이 그 폭 안에 정확히 맞도록 PC·모바일 모두 한 줄로 배치한다. 썸네일만 별도로 최대 폭이나 좌우 패딩을 두지 않으며 가로 스크롤을 만들지 않는다. 대표 사진은 화면 폭과 `48dvh` 높이 한도 안에 표시한다. 1장일 때는 썸네일 하나만, 0장일 때는 미등록 안내를 표시한다. 이미지 로드 실패는 오류와 재시도 버튼으로 알린다.
- 현재 저장소의 자료는 그룹별 단일 대표 이미지이며, Java/XML 조회에는 추가 사진 저장·조회 원본이 없다. 기존 API를 유지하며 프론트 모델·응답 검증에서 선택적 `imageUrls: string[] | null`을 지원한다. 사용자가 요청한 갤러리 디자인 예시로, 전체 조회 순서상 첫 셀과 첫 부서에 각각 기존 이미지 중 최대 5장을 연결한다. 각 모델의 `*_GALLERY_PREVIEW_IMAGES`가 예시 이미지 목록이며, DB에 저장하거나 실제 그룹별 활동 사진으로 새로 등록하지 않는다. 필터 변경 후 첫 카드가 달라져도 예시는 원래 첫 항목에만 적용하고, 나머지는 개별 등록 이미지·폴백을 유지한다. UI 테스트는 예시 사진의 로드·전환·중앙 좌표, 가로 스크롤 없는 썸네일 5칸 배치와 다른 항목의 단일/빈 사진 상태를 검증한다.
- 두 공동체 상세 팝업은 [NavigationDialogContent](../../../frontend/src/common/ui/dialog.tsx)의 내비게이션 아래 중앙 정렬을 공유한다. 두 `PageWrite`는 `w-fit`으로 팝업 자체도 콘텐츠 폭에 맞추고, 사진 좌우에는 본문 패딩·테두리·세로 스크롤바에 필요한 공간만 둔다. 화면의 안전 여백과 최대 폭 제한은 유지하며 공통 다이얼로그의 기본 폭은 바꾸지 않는다. 팝업이 열릴 때만 마운트하여 헤더 크기와 화면 리사이즈를 관찰하고, 닫힐 때 관찰을 해제한다. 기존 `DialogContent` 동작은 변경하지 않는다. 셀 화면 회귀 테스트는 프론트 폴더에서 `node --test tests\cellgroup.ui.test.mjs`로 실행하며 실제 조회 내용 우선 표시, 필터·동명 셀 선택, PC·모바일 위치·스크롤·닫기와 콘텐츠에 맞춘 팝업 폭을 검증한다.
- 셀 조회 SQL과 계층 fixture 검증은 루트에서 `.\gradlew.bat test --tests "com.main.app.common.auth.AccountMapperDatabaseTest.cellGroupQueriesUseOrganizationCategoriesAndExcludeEntireBranches" --tests "com.main.app.common.auth.AccountMapperDatabaseTest.nestedCommunityQueriesUseTheSameScopeAtEveryLevel"`로 실행한다. 두 번째 테스트는 임시 테이블을 사용하는 통합 테스트로 `TENANT_TEST_JDBC_URL`·`TENANT_TEST_DB_USER`·`TENANT_TEST_DB_PASSWORD`로 별도 검증 DB를 지정해야 하며, URL이 없으면 건너뛴다. 분류와 셀·구성원의 범위 격리, 빈 공동체, 제외 분기·다른 상위 조직·잘못된 레벨·과거/미래/미확정 조직개편 배제를 검증한다.
- 양육과정 조회 Mapper는 실제 콘텐츠 대신 고정 자리표시자 `{id: 1, title: "Course", content: "Course content template"}`를 반환한다. 화면은 현재 이 API를 사용하지 않는다. 실제 조회를 구현할 때 화면 모델과 서버 DTO의 변환 계약을 함께 정해야 한다.
- 양육과정 화면은 성인·청소년·어린이 탭에서 제공된 이미지와 [TwoWings PH](https://twowingsph.com/process)의 단계별 과정을 요약해 표시한다. 참고 과정의 기간은 우리 교회의 실제 운영 일정으로 간주하지 않는다. 어린이 이미지는 전학년·고학년·저학년 순서다. 화면 회귀 검증은 프론트 폴더에서 `node --test tests\course.ui.test.mjs`를 실행한다.
- [useLiveItems](../../../frontend/src/official/worship/live/liveHook.ts)는 최초 조회 전 `loading=true`로 시작하고 탭을 빠르게 전환해도 최신 요청 결과만 반영한다. 라이브 방송 상태의 `available=false`는 조회 실패가 아니라 기존 `live_stream` embed 폴백 신호이며, API 오류는 호출 화면이 폴백을 선택하도록 그대로 전달한다.
- 설교 화면(`/worship/sermons`)은 공통 [`common/article`](../../../frontend/src/common/article)을 사용하며, `official/worship/sermons/sermonsApi.ts`·`sermonsHook.ts`는 현재 참조하지 않는 레거시 모듈이다. `SermonController`는 `@Deprecated`로 `ArticleController`에 위임한다. 참조가 없다는 이유로 삭제하지 않는다.
- 검증: 프론트 폴더에서 `npm run build`, `node --test tests\official-worship-training-api.test.mjs`, `node --test tests\worship-time.ui.test.mjs`. 예배시간 UI 테스트는 앱 전체를 띄우므로 세션 검증(`/api/auth/check`)과 `authStore` fixture를 함께 응답해야 화면이 렌더링된다.

### 목회자소개·아웃리치·섬기는 사람들 조회 흐름

- `official/about/pastor`는 기준 구현이며, [pastorApi](../../../frontend/src/official/about/pastor/pastorApi.ts)는 `success`를 확인하고 조회 `data`가 프로필 객체 또는 `null`이 아니면 형식 오류로 알린다. 서버 메시지가 없는 업무 실패는 빈 메시지로 던지고 [pastorHook](../../../frontend/src/official/about/pastor/pastorHook.ts)이 작업별 기본 문구(`조회 중 오류가 발생했습니다.` 등)를 붙인다.
- `official/training/outreach` → `/api/official/training/outreach/getInfo` → `OutreachController.getInfo` → `OutreachService` → `OutreachMapper` 응답은 `ApiResponse<OutreachDto[]>` 배열이다. [outreachApi](../../../frontend/src/official/training/outreach/outreachApi.ts)의 `getInfo`가 `success`와 배열 형식을 확인하고 `getOutreachContent`가 화면 콘텐츠로 감싼다. 형식이 다르면 빈 지도로 숨기지 않고 오류를 던진다.
- [outreachHook](../../../frontend/src/official/training/outreach/outreachHook.ts)은 최초 조회 전 `loading=true`로 시작하고 최신 요청만 반영한다. [outreachPage](../../../frontend/src/official/training/outreach/outreachPage.tsx)는 조회 실패 시 오류 문구와 `다시 시도`를 표시한다.
- `official/about/people`은 [peopleApi](../../../frontend/src/official/about/people/peopleApi.ts)에서 `success`와 응답 형식을 확인하고 [peopleHook](../../../frontend/src/official/about/people/peopleHook.ts)이 최신 요청만 반영하며 화면이 `다시 불러오기`를 제공하므로 이번 정리에서 변경하지 않는다.
- 검증: 프론트 폴더에서 `npm run build`, `node --test tests\official-pastor-api.test.mjs`, `node --test tests\official-mission-api.test.mjs`.

### 헌금 안내·오시는 길 조회 흐름

- `official/about/contribution`은 `GET /api/official/about/contribution` → `ContributionController.getInfo` → `ContributionService` → `ContributionMapper`, `official/about/location`은 `GET /api/official/about/location` → `LocationController.getInfo` → `LocationService` → `LocationMapper` 흐름과 기존 URL을 유지한다.
- [contributionApi](../../../frontend/src/official/about/contribution/contributionApi.ts)와 [locationApi](../../../frontend/src/official/about/location/locationApi.ts)는 `ApiResponse.success`를 먼저 확인하고, `data`가 `null`인 미등록과 객체 형식을 구분한다. 필수 문자열·배열(계좌·규칙)이나 좌표(`lat`·`lng`, 선택 값이 있을 때 숫자) 형식이 다르면 빈 화면으로 숨기지 않고 `응답 형식이 올바르지 않습니다.` 오류를 던진다.
- [contributionHook](../../../frontend/src/official/about/contribution/contributionHook.ts)과 [useLocationInfo](../../../frontend/src/official/about/location/useLocationInfo.ts)는 최초 조회 전 `loading=true`로 시작하고 요청 번호로 최신 응답만 반영한다. 조회 실패 시 [contributionPage](../../../frontend/src/official/about/contribution/contributionPage.tsx)·[locationPage](../../../frontend/src/official/about/location/locationPage.tsx)가 오류 문구와 `다시 불러오기`를 표시하며, 이미 표시하던 값은 실패 응답으로 지우지 않는다. 미등록(`data: null`)은 오류가 아니므로 `등록된 헌금 안내가 없습니다.`·`등록된 오시는 길 정보가 없습니다.` 빈 상태 문구로 구분한다.
- 검증: 프론트 폴더에서 `npm run build`, `node --test tests\official-about-api.test.mjs`.

## 예배시간 조회/편집 화면

- [조회 화면](../../../frontend/src/official/worship/time/worshipTimeView.tsx)은 `/worship/time`, [편집 화면](../../../frontend/src/official/worship/time/worshipTimeWrite.tsx)은 `/worship/time/write`를 담당한다.
- 편집 버튼은 작성/수정 권한이 있을 때 표시한다. 편집 URL에 직접 접근하더라도 권한이 없으면 조회 화면으로 돌아간다.
- 조회·저장·삭제 API 응답의 `success`를 확인한다. 조회 실패는 오류 문구와 `다시 시도`로 안내하고, 저장·삭제 실패는 오류와 편집값을 유지한 채 호출 화면에 다시 던진다.
- 기존 항목 추가·수정·순서 변경·삭제 및 전체 삭제 기능을 유지한다. 저장/전체 삭제 성공 시 알림 후 조회 화면으로 돌아가며, 취소 시 변경을 저장하지 않는다. 조회 실패 시 재시도하고, 저장/삭제 실패 시 오류와 편집값을 유지한다.
- 편집은 예배별 접이식 카드로 제공한다. 카드 요약에 예배명·시간·장소를 표시하고, 첫 항목과 새 항목은 자동으로 펼친다. 모두 펼치기/접기, 모바일 세로 입력, 비고 다중 행 입력, 하단 고정 저장/취소 동작을 제공한다.
- 조회 구역은 현재 예배명과의 정확한 일치로 결정된다. `구분` 입력은 조회 구역 선택 기능이 아니며, 명시적인 구역 선택은 별도 데이터 모델 개선이 필요하다.

## 공식 홈 공지 팝업

- [공식 홈 팝업](../../../frontend/src/official/index/officialIndexPopup.tsx)은 기존 공지 조회 응답을 사용한다. DB/API 및 공통 Dialog 계약은 변경하지 않는다.
- 팝업은 공식 홈 전용 패널로 유지하며 범용 `common/popup`을 별도로 만들지 않는다. 조회 모델·팝업 타입·숨김 정책·순수 크기 계산은 [홈 모델](../../../frontend/src/official/index/officialIndexModel.ts)에 모으고, DOM 측정·브라우저 저장소 접근·이미지 상태는 패널에서 관리한다. 배너 관리/편집 모델은 홈 조회 계약과 별도로 유지한다.
- [팝업 CSS](../../../frontend/src/styles/officialIndexPopup.css)는 `styles`에서 관리하되 팝업 컴포넌트에서만 import하고 `official-popup` 선택자 범위를 유지한다. `global.css`에 추가하지 않는다. 전역/화면별 책임과 새 파일 생성 판단은 [프론트 구조 기준](../core/system-architecture.md#관리-범위와-파일-생성-기준)을 따른다.
- 모바일은 한 장씩, 데스크톱은 가용 폭에 맞춰 최대 두 장씩 수동 전환한다. 첫 배너부터 순서대로 묶음을 만들고 현재 배너가 포함된 묶음을 표시하므로 모바일에서 두 번째 배너를 보다가 PC로 바꾸면 첫 두 장을 함께 표시한다. PC·모바일 넘버링은 모두 `페이지 현재 / 전체`로 통일하며 한 묶음이나 단일 배너도 `페이지 1 / 1`로 표시한다. 나머지를 중복 표시해 두 장을 채우지 않는다.
- 홈 팝업 조회의 기존 5건 제한을 제거해 게시된 배너를 관리 순서대로 탐색할 수 있다. 예를 들어 표시 대상이 20건이고 PC에서 두 장씩 들어가면 10페이지로 탐색하며, 중요도에 따른 임의 제외나 자동 전환은 하지 않는다.
- 이미지 원본 비율과 가용 화면 높이로 크기를 계산한다. 모바일은 긴 세로형도 전체 이미지를 축소해 이미지 스크롤 없이 표시하고 카드 폭은 버튼 조작을 위해 유지한다. 긴 이미지의 작은 글씨는 새 탭 상세 링크에서 확인할 수 있다. PC의 긴 세로형은 이미지 내부 스크롤을 유지한다. 일반 모바일의 헤더·하단 버튼·전환 버튼은 화면 안에 유지한다.
- 화면을 채우지 않도록 전체 카드 높이는 화면의 78% 이내(모바일 최대 600px, 데스크톱 최대 640px)로 제한한다. 모바일 폭은 화면의 86%·최대 320px, 데스크톱 전체 폭은 최대 656px·배너별 최대 320px이다. 외곽 라운드는 4px과 약한 그림자로 정돈한다. 팝업 딤/콘텐츠는 사이트 헤더·모바일 메뉴보다 높은 2100/2101 레이어에 표시해 이미지 상단이 가려지지 않게 한다.
- 숨김 정책은 `com_post.popup_dismiss_option` → `BannerItem.dismissOption`의 `NONE / HOURS_4 / DAY / WEEK`를 따른다. `NONE`은 기간 숨김 버튼을 제공하지 않는다. 나머지는 선택 시점부터 4시간·24시간·7일간 숨기며, 배너 ID·정책·만료 시각을 localStorage에 저장해 브라우저 재실행 후에도 유지한다.
- 일반 `닫기`와 전체 닫기는 저장하지 않는다. 정책이 달라지거나 기간이 만료된 기록은 다시 노출한다. 기존 배열 순번 기반 sessionStorage 기록은 ID로 대응할 수 없어 이관하지 않는다.
- 이미지 로드 실패는 재시도와 상세 링크를 제공하고, 저장소 접근 실패는 알림으로 표시한다. 기간 숨김 저장이 실패하면 팝업을 유지하며 일반 닫기는 계속 사용할 수 있다.
- 프론트 폴더에서 `node --test tests\official-popup.test.mjs`, `npx tsc --project tests\official-popup.tsconfig.json --pretty false`, `npx playwright test --config tests\official-popup.playwright.config.ts` 및 `npm run build`로 검증한다. 팝업 UI 테스트는 기존 ERP 테스트 구성과 별도로 실행한다.

## 백엔드 표준

### 경로

src/main/java/com/main/app/official/about/pastor/

- PastorController.java
- PastorService.java
- PastorMapper.java
- dto/
  - PastorDto.java
  - PastorRequest.java

### mapper XML 경로

src/main/resources/mapper/official/about/pastor/

- PastorMapper.xml

### 네임스페이스 규칙

- XML namespace는 Java Mapper 전체 경로와 1:1로 맞춘다.
- 예: `com.main.app.official.about.pastor.PastorMapper`

### 메서드 규칙

- Controller와 Service의 표준 업무 메서드명은 조회 `getInfo`, 생성 `setCreate`, 수정 `setUpdate`, 삭제 `delRemove`다.
- pastor Mapper와 XML은 실제 SQL 역할에 따라 `selectProfile`, `insertProfile`, `updateProfile`, `softDeleteProfile`을 사용한다. Mapper 메서드명과 XML의 `id`는 정확히 일치해야 한다.
- 삭제는 물리 삭제가 아니라 업무 데이터의 소프트 삭제를 사용한다. pastor는 기관 행 자체가 아니라 프로필 삭제 상태를 변경하므로 일반 행의 삭제 컬럼 처리와 구별한다.

## 프론트엔드 표준

### 경로

frontend/src/official/about/pastor/

- pastorPage.tsx
- pastorHook.ts
- pastorApi.ts
- pastorModel.ts

### 구조 규칙

- 화면 단일화면이면 `Page` 중심 구조로 만든다.
- 목록/상세/작성 화면이 나뉘면 `List/View/Write` 구조를 우선한다.
- 공통 로직은 `frontend/src/common`을 확인하고 재사용한다.
- pastor Page의 import는 React, 공통 기능, 업무 기능 순으로 구분한다. 공통 경로에는 `@/common`을 사용하고 같은 Model의 값과 타입은 `type` 표시로 함께 가져온다.
- 공식 화면은 화면 종류에 맞는 PageShell을 사용한다. 권한, 첨부, 에디터 등은 해당 기능이 필요한 화면에서만 가져오며, Page는 업무 Hook을 통해 Api를 호출한다.
- 업무 이름과 역할이 드러나는 명시적인 조건문과 함수명을 우선한다. 복잡한 삼항 연산자를 중첩하지 않고, 주석은 함수의 목적이나 쉽게 놓치는 상태·오류 흐름을 설명한다. 자명한 코드마다 주석을 붙이거나 `?.`, `??` 사용을 일률적으로 금지하지 않는다.
- pastor처럼 진입 컴포넌트의 상태·함수 구조 분해와 JSX 시작 태그의 속성은 한 줄로 정리한다. 단, 가독성이 떨어지는 긴 표현식까지 억지로 한 줄에 넣지 않고 이벤트 함수나 표시값을 의미 있는 이름으로 분리한다. PageShell의 `actions`처럼 JSX 값을 받는 속성은 `const actions = (...)`로 먼저 분리해 `<ListPageShell actions={actions}>` 한 줄로 두고, `asChild` Slot 자식이 공백 텍스트와 섞이지 않게 한다.
- 조회 응답을 편집 폼으로 바꾸는 순수 변환은 `pastorModel.ts`의 `toForm`에 모아 초기 동기화와 취소에서 재사용한다. Page 진입 컴포넌트를 먼저 두고 입력 이벤트는 그 안의 이벤트 구역에, 조회 전용 보조 컴포넌트는 그 아래에 둔다. 위치 조정만을 위해 새 파일이나 역할별 폴더를 만들지 않는다.

### 이름 규칙

- React 상태와 화면 표시에 쓰는 파생 boolean은 `is*`·`can*`·`has*`·`show*`로 시작한다. 예: `isEditMode`, `canSave`, `hasHistorySnapshot`, `showGuide`. 조회와 저장을 함께 나타내는 화면 조건은 pastor의 `loading`처럼 합성 값을 허용하고, effect 정리용 지역 플래그는 `cancelled`처럼 의미가 드러나면 그대로 둔다.
- 사용자 이벤트 핸들러는 `handle*`로 짓고, 자식 컴포넌트에 전달하는 콜백 prop만 `on*`을 쓴다. 예: `handleEditStart`, `onImagesChange`.
- ref는 `*Ref`로 끝낸다. 요청 번호 카운터만 `latestLoadId`, 함수 안 지역 번호는 `loadId`·`saveId`·`deleteId`로 둔다.
- 여러 ID를 다루는 값은 `*Ids`로 짓는다. 예: `deletedFileIds`.
- JSX 값을 담는 변수는 전달하는 속성 이름과 같게 두고(`actions`, `headerExtra`), 스타일 문자열은 `*ClassName`·`*Style`로 끝낸다.
- 모듈 수준 상수는 `SCREAMING_SNAKE_CASE`로 짓는다. 예: `INITIAL_FORM`, `PASTOR_MAX_FILES`.
- 한두 글자 이름과 의미를 알 수 없는 축약(`S`, `imgUrl`, `b`, `t`, `act`, `idx`, `res`, `json`, `arr`)을 쓰지 않고 업무 의미가 드러나는 이름을 쓴다. 이벤트 인자(`event`)·사용하지 않는 인자(`_`)처럼 관례가 분명한 이름은 그대로 둔다. 기존 화면을 정리할 때도 이 기준을 적용해 `S`→`toSafeText`, `imgUrl`→`resolveImageUrl`, `act`→`opacityClassName`, `selected`→`isSelected`, `sLen`→`slideCount`, `dragging`→`isDragging`, `onMD`→`handleMouseDown`처럼 역할이 드러나는 이름으로 바꾼다.
- `map`·`forEach`·`find`·`filter`의 인자는 값의 의미를 담아 짓는다. 예: `(item, slideIndex)`, `(item, dotIndex)`, `(newsItem)`, `(section, itemIndex)`, `(step, stepIndex)`, `(line, lineIndex, lines)`. 인덱스는 `index`가 문맥상 하나뿐일 때만 쓰고, 상태 변수 `index`처럼 같은 스코프의 값과 겹치면 `*Index`로 구분한다.
- 문자열 연결(`"px" + value`)이나 덧셈으로 만든 클래스·URL은 템플릿 리터럴로 정리한다. 예: 목록 key는 `` `${item.id}-${slideIndex}` `` 형태로, 게시글 링크는 `` `/news/bulletin/view?rqstNo=${bulletin.id}` `` 형태로 만든다.
- JSX 곳곳에서 되풀이되는 조건부 클래스 문자열은 지역 상수(`tabButtonClassName`, `indicatorClassName`, `imageGridClassName`)로 한 번만 선언하고, 단일 boolean으로 분기하는 클래스는 `className={cn("...", isActive ? "..." : "...")}` 한 줄로 둔다.
- fetch 응답 변수는 `response`, 파싱한 본문은 `payload`로 둔다. `res`·`json`은 쓰지 않는다.
- `data-*` 속성 이름도 축약하지 않는다. 예: 슬라이드 인덱스는 `data-slide-index`를 쓰고 `data-idx`를 쓰지 않는다.

### 주석과 배치 순서

- Api는 `import` → 응답 형식 가드 → `~Api` 객체 → `checkResponse` 순서로 두고, 가드에는 어떤 응답을 정상으로 보는지 한 줄 설명을 붙인다. 파일 상단의 `File Name` 주석은 해당 모듈에 이미 있는 경우 그대로 유지한다.
- Hook은 상태 선언 → 최신 요청 번호 → 조회 → 저장 → 삭제 순서로 두고, 상태·오류 흐름을 설명하는 주석은 해당 선언 바로 위에 둔다. 최신 요청 번호 ref는 `latestLoadId`, 함수 안 지역 변수는 `loadId`·`saveId`·`deleteId`로 둔다.
- Page는 조회 트리거 → 이벤트 핸들러 → JSX 순서를 따르고, 로딩·오류·빈 상태·본문 블록은 각각 빈 줄 한 줄로 구분한다. 본문은 `loading`·`error`가 해소된 뒤에만 표시해 이전 값과 오류 문구가 겹치지 않게 한다.
- 블록 안에서 의미가 바뀌는 지점만 빈 줄로 나누고, 연속 빈 줄·줄 끝 공백·파일 끝의 불필요한 빈 줄을 남기지 않는다. 조회·저장·삭제 요청 번호 가드는 조회에만 두지 않고 오래된 응답이 오류와 로딩 표시를 바꾸지 않도록 저장·삭제에도 같은 기준으로 적용한다.

### 기준 구현을 읽는 순서

| 순서 | 파일 | 확인할 책임 |
|---|---|---|
| 1 | [OfficialRoutes.tsx](../../../frontend/src/router/OfficialRoutes.tsx), [pastorPage.tsx](../../../frontend/src/official/about/pastor/pastorPage.tsx) | URL 연결, 화면 구성, 편집·취소·검증과 사용자 이벤트 |
| 2 | [pastorHook.ts](../../../frontend/src/official/about/pastor/pastorHook.ts) | 조회·저장·삭제 순서, 작업 상태와 결과 메시지 |
| 3 | [pastorApi.ts](../../../frontend/src/official/about/pastor/pastorApi.ts), [pastorModel.ts](../../../frontend/src/official/about/pastor/pastorModel.ts) | HTTP 요청·응답 확인과 조회·폼·저장 데이터의 형태 및 변환 |
| 4 | [PastorController.java](../../../src/main/java/com/main/app/official/about/pastor/PastorController.java), [PastorService.java](../../../src/main/java/com/main/app/official/about/pastor/PastorService.java) | HTTP 계약, 서버 컨텍스트, 업무 처리와 트랜잭션 |
| 5 | [PastorMapper.java](../../../src/main/java/com/main/app/official/about/pastor/PastorMapper.java), [PastorMapper.xml](../../../src/main/resources/mapper/official/about/pastor/PastorMapper.xml), [DTO](../../../src/main/java/com/main/app/official/about/pastor/dto/) | Mapper 입력·결과 타입, SQL 조건과 바인딩 |

예를 들어 조회는 `PastorPage`의 초기 effect → `loadProfile` → `pastorApi.getInfo` → `GET /api/official/about/pastor/getInfo` → `PastorController.getInfo` → `PastorService.getInfo` → `PastorMapper.selectProfile` → 같은 id의 XML 순서다. 공통 client의 기본 API 경로는 `/api`이며 환경 설정에 따라 달라질 수 있다. Service는 결과가 있으면 첨부를 더하고, 결과가 없으면 `null`을 반환한다.

저장은 Page의 입력 검증과 `toSaveRequest` → Hook의 등록·수정 선택 → Api의 multipart 생성 → Controller의 `request` JSON과 선택적 `files` → Service의 검증·Mapper·첨부 처리 순서다. 저장 성공 뒤 Hook이 서버 결과를 재조회한다. 삭제는 같은 경계를 거쳐 프로필과 첨부를 소프트 삭제한다.

초기 `useEffect`는 화면 반영 후 조회를 시작하는 곳이지 통신 완료 콜백이 아니다. 통신 완료 처리는 Hook의 `await` 다음 성공 처리와 `catch`/`finally`에 있으며, `[info]` effect는 조회값이 바뀐 뒤 폼을 동기화한다.

## 개발자 친화적 구현 기준

### 요청 컨텍스트와 경계

- Controller는 HTTP 입력과 응답을 연결하고, 업무 로직은 Service에 둔다. JSON 요청은 기능별 Request DTO로 받고, multipart 요청의 파일 파트는 DTO와 분리해 명시적으로 처리한다.
- pastor Controller는 업무 가공 없이 Service에 전달하고 표준 응답을 반환한다. Service가 프로필과 첨부 목록을 결합하며, 저장 시 입력 DTO를 변경하지 않고 기본값과 서버 컨텍스트를 Mapper 입력에 반영한다. 프로필이 없으면 첨부 목록을 조회하지 않고 null을 반환한다.
- 목회자 챗봇은 공식 화면 Service를 호출하지 않고 `common/chatbot/provider`의 `ChatbotPastorService`와 `ChatbotPastorMapper`, 대응하는 별도 XML에서 필요한 정보만 조회한다. 두 조회는 같은 기관·사업장 및 활성 조건을 유지하며 조회 조건 변경 시 함께 검토한다.
- Pastor의 삭제 여부와 노출 방식은 `com_corp.pastor_profile_deleted`, `pastor_display_mode`로 관리한다. 삭제해도 기관 행과 기관 활성 상태는 보존하며 첨부는 소프트 삭제한다. 재등록하면 Pastor 삭제 상태가 해제되고 기존 기관 정보는 보존된다. 기존 데이터는 기본적으로 표시되며 노출 방식은 `split-editor-image`다.
- [신규 테이블 DDL](../../table/com_corp.sql)에는 pastor 컬럼과 노출 방식 제약이 있지만 기존 DB에 적용할 마이그레이션 SQL은 현재 저장소에 없다. 배포 전 실제 스키마와 기존 데이터·기관 활성/삭제 상태를 확인하고 별도 이관 및 검증 절차를 마련한다. 신규 테이블 DDL을 기존 테이블의 마이그레이션으로 실행하지 않는다.
- Pastor 회귀 검증은 `.\gradlew.bat test --tests "com.main.app.official.about.pastor.*" --tests "com.main.app.common.chatbot.provider.PastorProviderTest"`와 프론트 폴더의 `node --test tests\pastor.ui.test.mjs`를 사용한다. DB 매퍼 검증은 별도 임시 PostgreSQL 연결 정보 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`가 없으면 건너뛴다.
- 공지·주보·갤러리, 행사 일정, 예배시간, 연혁, 셀가족·섬기는 공동체 챗봇도 화면 Service와 분리된 전용 조회 경로를 사용한다. 화면과 챗봇의 조회 조건, 정렬 및 고정 소개 문구를 변경할 때 양쪽을 함께 확인한다.
- 양육과정 챗봇은 화면과 동일한 임시 조회 결과를 별도 Mapper로 반환한다. 실제 양육과정 데이터를 구현할 때 화면과 챗봇을 함께 전환해야 한다.
- 헌금과 영상 챗봇은 화면 Service 대신 전용 Service를 사용한다. 임시 헌금 계좌·규칙과 영상 대체 데이터 SQL은 공통 SQL 조각을 화면과 공유하고, YouTube 재생목록 연동도 공통 서비스로 공유한다.
- 설교 챗봇은 레거시 `official_sermon` 대신 현재 화면의 `com_post`에서 요청 사업장의 공개 설교를 조회한다. 설교 메타데이터는 화면에서 저장하는 JSON 키와 기존 컬럼을 함께 읽는다.
- 주일학교·청년부·경조사 게시판은 기존 목록 SQL이 제거된 상태이므로 챗봇 전용 Service에서도 명시적으로 조회 불가 오류를 발생시킨다. 대체 게시판과 데이터 범위를 확인해 구현하기 전까지 빈 목록을 정상 결과로 반환하지 않는다.
- 기관·사업장 범위는 `TenantDomainService.requireCurrentScope()`로, 로그인 사용자 정보가 필요한 경우 `UserService.requireCurrentUser(request)`로 확인한다. 클라이언트가 보낸 tenant/user/audit 값을 신뢰하거나 Request DTO에 인증 컨텍스트를 섞지 않는다.
- `RequestContextService.scope()`는 공개 조회의 범위를 제공하고, `current()`는 로그인과 사업장 일치 여부를 확인한 후 전용 `RequestContextMapper`와 XML에서 현재 사용자에게 필요한 공통값만 조회해 범위·작업자 ID·요청 IP·사번을 묶는다. 사번은 현재 사업장의 `sys_user.employee_no`이며 연결되지 않은 계정에서는 null이다. 사용자 활성·삭제·잠금 조회 조건은 `UserMapper.selectCurrentUser`와 일치시킨다. HTTP 요청이 없는 배치에서는 사용하지 않고 명시적으로 범위를 전달한다. 컨텍스트를 응답이나 로그에 통째로 담지 않는다.
- `sessionMap`, `request.getMap()` 같은 범용 Map이나 HTTP 요청 객체를 새 서비스 계약으로 도입하지 않는다. 필요한 컨텍스트는 `TenantScope`, `UserDto.CurrentUser` 등 타입이 있는 값으로 전달하고, Controller와 Service 사이의 전달 방식은 기능 흐름 안에서 일관되게 유지한다.
- 파일이 있다는 이유만으로 전체 요청을 하나의 객체에 억지로 합치지 않는다. 파라미터를 줄이는 것보다 요청 계약의 출처와 타입을 분명히 하는 것을 우선한다.

### Mapper 입력 표준

- Service는 기본값을 보정한 업무 필드와 검증된 서버 컨텍스트를 타입 객체로 합쳐 Mapper에 전달한다. 클라이언트의 `PastorRequest`에 기관·사업장·감사 필드를 추가하지 않는다.
- pastor의 Mapper 입력 타입은 별도 파일 대신 기존 `PastorDto` 내부에 둔다. 등록·수정은 생성 후 setter로 값을 설정하는 `PastorDto.SaveCommand`, 삭제는 범위와 감사정보만 담는 record `PastorDto.DeleteCommand`를 사용한다. 내부 타입 선언은 응답 필드를 추가하지 않으며 클라이언트 요청 DTO와도 별개다. 첨부 삭제 ID는 공통 첨부 서비스에 전달하고 프로필 SQL 입력에는 포함하지 않는다.
- 같은 업무의 응답 구성요소와 DB 조회 행은 대표 DTO의 내부 타입으로 모은다. Contribution은 `ContributionDto.Account`·`Rule`, History는 `HistoryDto.YearRow`·`EventRow`, People은 `PeopleDto.MemberRow`·`EducationRow`·`CareerRow`를 사용한다. 요청은 별도 Request로 유지하며 DB 조회 타입과 화면 응답 타입의 식별자·날짜·JSON 계약을 합치지 않는다.
- pastor Mapper는 단일 객체를 `@Param` 래핑 없이 직접 받는다. 조회는 `TenantScope`, 변경은 `MapperContext`를 구현한 입력을 전달한다. XML은 필요한 공통값 예를 들어 `#{ctxTenantId}`, `#{ctxBranchId}`, `#{ctxActorId}`, `#{ctxClientIp}`와 업무값 `#{chiefName}`을 루트에서 참조한다. `ctxEmployeeNo`도 제공되지만 pastor XML에서는 사용하지 않는다. 공통값 이름은 출처 표시일 뿐 SQL 범위 조건이나 업무 권한 검사를 대신하지 않는다.
- `SaveCommand`처럼 일반 클래스로 구현한 Mapper 입력은 MyBatis 바인딩을 위해 `MapperContext`의 공통값을 JavaBean getter로 노출한다. 공통값은 별도로 설정하지 않고 검증된 `context`에서만 파생한다.
- `ctx` 접근자는 서버가 확인한 컨텍스트 전용이다. 업무 입력에서 재정의하거나 클라이언트 입력으로 대체하지 않는다. 변경 대상 직급 등 업무값은 별도 필드로 구분하며, 공통 인터페이스가 직급·권한을 자동 검증한다고 가정하지 않는다.
- 범용 Map이나 요청 DTO 상속 대신 명시적인 필드의 입력 객체를 사용한다. pastor의 등록·수정 입력은 각 메서드에서 구성하므로 기본값과 필드가 일치하도록 유지하고 Mapper 프록시 전달 및 실제 JDBC 파라미터 바인딩을 테스트한다.
- Mapper 입력을 한 객체로 감싸는 것만으로 Pastor 패턴을 적용한 것이 아니다. 변경 command는 업무 필드를 루트 속성으로 노출하고, 대응 XML도 `#{yearLabel}`, `#{eventDate}`처럼 루트 속성을 바인딩한다. DTO를 command 안에 중첩해 `#{year.yearLabel}`처럼 다시 여러 단계로 참조하지 않는다.
- Mapper 인터페이스를 바꾸면 XML도 같은 변경에서 함께 수정한다. namespace와 statement id, 입력 속성, 결과 DTO 매핑, 생성 키 `keyProperty`가 실제 Java 타입과 맞아야 한다. 조회 결과는 필요에 따라 명시적 `resultMap`으로 필드 대응을 드러내고, SQL 컬럼·SET·WHERE 정렬은 [PastorMapper.xml](../../../src/main/resources/mapper/official/about/pastor/PastorMapper.xml)을 비교 기준으로 삼는다. 주석 추가만으로 구조 변경을 대체하지 않는다.
- `resultMap`은 이를 사용하는 `select` 바로 위에 둔다. 여러 `select`가 같은 `resultMap`을 공유하면 중복 정의하지 않고 첫 사용 `select` 바로 위에 한 번만 선언한다.
- Mapper 검증은 프록시 호출 여부에 그치지 않고 MyBatis `ParameterHandler`로 조회 범위와 각 command의 실제 바인딩 값·순서를 확인한다. DB 환경변수가 없어 통합 테스트가 건너뛰어도 이 바인딩 검증과 XML statement 파싱은 실행 가능한 테스트로 유지한다.

### 첨부파일

- 서버는 공통 `AttachmentService`를 사용하고 프론트는 `frontend/src/common/attachment`의 `Attachment`와 `useAttachment`를 우선 재사용한다.
- 일반 첨부의 조회·저장·삭제 호출은 [공통 첨부파일 기준](../core/attachment.md)을 따른다. pastor는 사업장별 단일 업무에 맞는 공통 첨부 메서드를 사용하고 신규 파일과 삭제 ID를 `saveScopeFiles`에 함께 전달한다.
- `pgmId`, `refId`, `fileUsage`를 기능의 첨부 참조 계약으로 일관되게 사용한다. 파일 ID 삭제 시 서버에서 현재 tenant와 요청 도메인의 파일 소유권을 확인하고, 물리 삭제 대신 소프트 삭제 정책을 따른다.
- pastor 이미지는 `AttachmentService`에서 조회한 `fileList`와 공통 다운로드 URL로 표시한다. 기관 테이블의 레거시 `photo_path`는 프로필 조회·DTO 매핑에 포함하지 않으며 DB 컬럼 자체는 보존한다.
- 프론트는 기존 파일, 신규 파일, 삭제 대상의 상태를 명확히 구분하고 저장 성공 후 목록을 다시 동기화한다. 업로드 후 본문 저장이 실패하거나 취소될 때 임시 파일을 정리하는 책임도 API 흐름에서 확인한다.
- 파일 저장·삭제 실패를 성공 응답으로 감추지 않는다. DB 트랜잭션만으로 파일시스템 작업이 되돌려진다고 가정하지 말고, 실패 시 정합성·정리 방식을 검토한다.

### 프론트 상태와 검증

- `Page`는 화면과 사용자 액션, `Hook`은 로딩·오류·업무 흐름, `Api`는 공통 client 호출, `Model`은 응답·요청 타입을 담당한다. API 계약과 TypeScript 모델은 함께 변경한다.
- pastor의 저장·삭제 성공과 조회·저장·삭제 오류 메시지는 업무 Hook에서 관리한다. Page는 해당 메시지를 표시하고 화면 입력 검증 메시지는 별도로 관리한다.
- 편집 시작·취소와 저장 전 검증 시 이전 작업 메시지를 지우며 입력 검증 오류는 오류 색상으로 표시한다. 조회 결과와 편집 취소는 같은 폼·첨부 복원 함수를 사용한다.
- pastor는 최초 조회 전·조회 실패·미등록을 구분하고 조회 실패 시 재시도를 제공한다. 저장이 성공했지만 재조회가 실패하면 저장 완료를 알리고 조회 성공 전에는 다시 편집하지 않는다.
- pastor의 조회 요청이 겹치면 최신 요청만 결과와 로딩 상태를 반영한다. 저장 후 조회가 더 최신 요청에 의해 무시된 경우는 조회 실패로 표시하지 않는다. 조회와 저장·삭제의 진행 상태를 분리해 어느 하나만 완료되어도 다른 작업의 로딩 표시가 꺼지지 않도록 한다.
- pastor Api는 HTTP 오류를 그대로 전달하고 표준 응답의 `success`가 true가 아니면 서버 메시지를 담아 오류를 발생시킨다. Hook은 서버 메시지를 우선 표시하고 메시지가 없는 오류에 조회·저장·삭제별 기본 문구를 사용한다.
- pastor Api의 등록·수정은 같은 파일의 `createProfileFormData`로 JSON `request`와 신규 `files`를 구성한다. 전송 경로와 multipart 계약은 변경하지 않는다.
- pastor는 조회 결과 `info`, 편집 상태 `form`, 저장 요청 `request`를 구분하고 각 타입을 `PastorInfo`, `PastorForm`, `PastorRequest`로 정의한다. `toSaveRequest`는 편집값에 첨부 제한과 기관 필드 기본값을 반영한다. 화면에 없는 기관 필드도 기존 저장 계약에 맞춰 유지한다.
- 공통 첨부 URL 생성은 `attachmentApi.buildDownloadUrl`을 사용한다.
- 화면 검증은 사용자 경험을 위한 것이며, 권한과 업무 규칙은 서버에서도 검증한다. 반복되는 폼에는 선언형 검증 규칙이나 공통 helper를 고려하되, 한 화면만을 위해 과도한 추상화를 만들지 않는다.
- 입력값만으로 판단 가능한 검증은 기존 Model의 명시적인 필수 체크 함수로 모으고 Page는 결과 표시와 저장 요청 차단을 담당한다. 필수 체크 함수는 개별 필드만이 아니라 전체 저장 요청을 받아 필드별 검증을 함수 안에서 구분하며, 다른 필수 체크도 같은 진입점에 추가한다. 기존 `common/ui/form`의 검증·오류 표시 기능을 우선 재사용한다. History는 `validateHistoryRequiredFields(request)` 안에서 현재 연도 필수값·원문 10자 제한·숫자 4자리·1900~3000 범위·편집 목록의 중복을 확인하고 `HistoryValidationErrors.timeline`으로 연도별 오류를 반환한다. `2020`과 `2020년`은 같은 연도로 판단하지만 요청 라벨은 변경하지 않는다. 표시용 `toYearNumber`의 4자리 절단 규칙으로 저장 입력을 검증하지 않는다. 빈 목록 저장은 유지하며, DB의 비공개 연도·사업장·첨부 소유권과 저장 시점의 최종 검증은 서버에 남긴다.
- 저장·삭제·결재처럼 목적이 다른 동작은 명시적인 작업으로 표현한다. 문자열 상태값 하나에 여러 업무 단계를 숨기지 않는다.
- 비동기 오류 시 성공 후속 처리를 실행하지 않고, 로딩 상태는 성공·실패 모두에서 복구한다. 여러 단계의 작업은 각 단계의 실패와 재시도 조건을 분명히 한다.

### 화면 배치와 공통 UI

- 공식 화면의 제목·설명과 바깥 패널은 화면 종류에 맞는 `ListPageShell`, `DetailPageShell`, `FormPageShell`에 맡기고 화면에서 제목을 중복 작성하지 않는다. 메뉴·route와 shell의 책임은 저장소 [공통 지침](../../../AGENTS.md)을 따른다.
- 페이지 제목·설명의 원본은 `sys_menu.menu_nm`·`sys_menu.menu_summary`이며, 메뉴 API의 `menuName`·`menuSummary`를 `currentMenu`에서 읽어 shell이 표시한다. 업무 API나 정적 모델의 `headline`·`summary`, SQL에서 만든 소개 문구를 본문에 추가해 우회하거나 중복 표시하지 않는다. 부서명·게시글 제목·양육 단계처럼 실제 업무 항목을 식별하는 제목은 페이지 제목과 구분해 유지한다.
- 입력은 기존 `Button`, `Input`, `FormField`, 첨부와 에디터 등 필요한 공통 컴포넌트를 먼저 확인한다. `FormField`는 일반 자식을 받는 래퍼가 아니라 라벨과 접근성 속성을 입력 컴포넌트에 전달하는 함수형 자식을 사용한다.
- pastor 편집 패널의 `p-5 md:p-6`은 내부 여백, `gap-4`는 직접 자식 사이 간격이다. 기본 설정과 브라우저 16px 기준으로 각각 20px/24px와 16px이며 `md`는 48rem(기본 768px) 이상이다. `bg-slate-50/60`은 배경색의 불투명도다.
- 편집 패널의 `grid-cols-1 md:grid-cols-2`는 격자를 정의하지만 현재 직접 자식은 넓은 화면에서 `md:col-span-2`로 전체 폭을 차지한다. 노출 방식 두 선택지는 **내부의 별도 격자**가 두 열로 배치한다. 조회 화면의 `gap-6`과 이미지 240px 열도 pastor 표시 방식의 예시이지 모든 업무의 필수값이 아니다.
- 버튼 자체의 크기는 기존 `size`와 필요할 때 `className`으로 조정하고, 버튼 사이 간격·정렬은 부모 묶음에서, 화면 내 위치는 부모 레이아웃에서 조정한다. `size="sm"`은 폭뿐 아니라 높이·글자 크기도 바꾼다. `ml-2` 같은 여백은 절대 좌표가 아니며 부모 배치와 가용 공간에 영향을 받는다.
- 반복되는 모양만 보고 새 전역 컴포넌트나 속성을 만들지 않는다. 예배시간은 반복 카드·하단 고정 버튼이고 연혁은 날짜와 설명의 열 너비가 다르다. 여러 실제 화면의 의미·예외·모바일·키보드 접근성과 기존 화면 영향을 확인한 뒤 공통 계약을 정한다. 한 화면의 예외는 우선 그 화면에서 관리한다.
- ERP 등 workspace는 공식 단일 화면과 계약이 다르므로 [workspace 기준](../core/workspace-layout.md)을 별도로 따른다.

## 확장 시 확인 순서

1. 대상 업무의 현재 route·메뉴·권한, API 호출자, DTO, SQL·테이블, 첨부와 다른 소비자를 파악한다. 기존 동작과 데이터 계약을 기록하고 기준 구현의 화면 동작이나 레거시 요청 객체를 그대로 복사하지 않는다.
2. 위 읽는 순서에 따라 각 파일의 책임을 정하고 가장 가까운 `frontend/src/common` 기능과 백엔드 공통 서비스를 먼저 찾는다. 목록·상세·작성 분리나 workspace 계약은 대상 업무에 맞게 선택한다.
3. 이관에서는 기존 URL·HTTP 방식·응답·미표시 필드·첨부 참조와 삭제 상태를 보존할 수 있는지 확인한다. DB 변경이 필요하면 스키마·제약·기존 데이터·이관 순서와 복구 방식을 별도로 검토한다. 참조가 없다는 이유만으로 레거시 파일이나 데이터를 삭제하지 않는다.
4. Controller/Service/Mapper/XML 및 프론트 Model/API의 타입·이름·경로를 함께 확인한다. 각 SQL과 JOIN에서 기관·사업장 및 삭제 조건을 직접 검증하고 클라이언트의 범위·감사 값을 신뢰하지 않는다.
5. 성공뿐 아니라 미등록·조회 실패와 재시도·저장 실패·저장 후 재조회 실패·삭제·첨부 취소와 보존을 해당 업무의 계약에 맞춰 검증한다. 관련 기존 테스트를 우선 활용하며 화면마다 독립 테스트 파일을 기계적으로 만들지 않는다. 백엔드는 관련 테스트와 `.\gradlew.bat compileJava`, 프론트는 관련 테스트와 `npm run build`를 실행한다.

## 기존 기능을 기준 구현처럼 개선할 때

- 사용자가 “기존 기능을 Pastor처럼” 또는 “Pastor와 같은 형식으로” 개편해 달라고 하면, 기본 범위는 Pastor의 역할 분리와 개발자 친화적인 작성 방식을 참고해 구조를 개선하는 것이다. 이를 Pastor의 업무 모델, 화면 흐름, API·저장 계약까지 동일하게 바꾸라는 뜻으로 해석하지 않는다.
- 먼저 대상의 Controller, Service, Mapper 인터페이스, Mapper XML을 각각 Pastor 대응 파일과 직접 비교한다. 요청한 계층마다 실제 구현 구조를 적용하고, 주석만 추가하거나 Java 변경으로 XML 변경을 대신하지 않는다. 이미 같은 책임 분리가 되어 있는 부분은 불필요하게 다시 나누거나 이름을 바꾸지 않는다. 필요한 차이만 좁혀 수정하고, 업무 동작이나 계약을 바꿀 필요가 있다면 그 변경을 별도 요구사항으로 다룬다.
- 예를 들어 `official/about/history`를 Pastor처럼 개선하더라도 연도-사건 구조, `/about/history` 조회와 보호된 `/about/history/write` 화면, 기존 API·저장 방식, 첨부 ID와 레거시 이미지 경로, 기관·사업장 범위, 잠금·소프트 삭제 동작을 유지한다. History를 Pastor의 단일 프로필 화면이나 멀티파트 저장 구조로 바꾸거나 별도 소비자인 챗봇 연혁 조회와 합치지 않는다.
- History 변경 command는 `HistoryDto`의 루트 필드로 업무값과 `MapperContext`를 제공한다. `HistoryMapper.xml`도 해당 루트 필드와 루트 `keyProperty`를 사용하고, 조회 DTO는 명시적 resultMap으로 매핑한다. History의 XML 검증은 `HistoryMapperDatabaseTest`의 전체 statement 확인 및 MyBatis 파라미터 바인딩 테스트를 포함한다.
- History는 `HistoryDto`와 `HistoryRequest` 두 파일에서 조회 행·응답·요청의 책임을 구분한다. Controller가 기존 요청 범위·세션 작업자·원격 IP를 `RequestContext`로 전달하며, Service가 컨텍스트를 다시 구성하지 않는다. 이는 공통 `RequestContextService.current()`의 사용자 DB 조회와 인증 정책으로 전환한 것이 아니다.
- History 저장은 요청·기존 식별자 검증, 연도·사건 동기화, 첨부 정리 단계로 구분한다. 비공개 연도 번호는 집합으로 확인하며, 이미 검증한 요청의 중복 null 검사는 반복하지 않는다. 사건 삭제 후 연도 삭제, 생성 키 전달, 요청 순서와 입력 객체 보존, 저장 후 비공개 사건을 포함한 첨부 참조 재조회는 유지한다. 첨부 삭제에서는 이미 조회한 파일을 소유권 검증에 전달해 재조회를 피한다.
- History의 공개 등록·수정 진입점과 잠금·트랜잭션은 유지한다. 전체 삭제는 공개·비공개 연혁 모두를 소프트 삭제하며, 목록 저장에서 비공개 행을 보호하는 동작과 구분한다. Service는 공개 진입점을 먼저 배치하고 저장 흐름, 검증, 첨부 처리와 응답 변환을 업무 단위로 묶는다. 단순 생성자 래퍼나 단계별 새 Service·DTO는 추가하지 않는다.
- History의 ID 집합은 `...Ids`로 명명하고, 존재·공개 여부 검증과 중복 ID 등록을 별도 조건으로 표현한다. 사건 삭제는 부모 연도 제거와 공개 사건 제거를 지역 boolean 변수로 구분하며, 첨부 삭제 후보는 기존 이미지 ID 집합을 변경하지 않고 별도 집합으로 계산한다. 작업자 검증과 잠금은 `validateActorAndLockScope`에 함께 둔다. 기본값으로 파싱 오류를 숨기는 `NumberUtil`이나 전달 헤더를 우선하는 `ClientIpUtil`로 기존 검증·원격 IP 계약을 대체하지 않는다.
- People 조회는 한 번 확인한 기관·사업장 범위를 인사와 학력·경력 조회에 전달한다. 상세 조회 입력은 `PeopleDto.DetailQuery`의 루트 범위와 사번을 사용한다. 기존 POST·PUT·DELETE 경로는 Controller와 Service에서 호출되지만 Mapper SQL이 `SELECT 1`인 자리표시자이므로 실제 인사 변경 기능으로 간주하지 않는다. 대상 식별자, 권한, 입력·감사 및 삭제 계약을 확정하기 전에는 구현하거나 제거하지 않는다. `peoplePageWrite`는 이름과 달리 조회 화면의 상세 컴포넌트다.
- People은 `PeopleDto`와 `PeopleRequest` 두 파일을 유지한다. 같은 본문의 프로필별 상세 설정 오버로드 대신 각 프로필 구성부에서 학력·경력을 설정한다. DB의 `LocalDate`를 화면 날짜 문자열로 변환하는 함수는 별도 책임이므로 유지한다.
- Location의 고정 안내와 Contribution의 고정 안내·계좌·규칙은 기존 값을 유지한다. 화면과 챗봇은 각각의 Mapper XML에 SQL을 직접 두므로 값 변경 시 두 소비자의 내용과 동작을 함께 검증한다. DTO 파일을 단순히 줄이기 위한 병합이나 레거시 제거는 하지 않는다.
- Contribution의 계좌·규칙은 응답 구성요소이므로 `ContributionDto` 한 파일의 내부 타입으로 관리한다. 챗봇의 별도 DTO와 업무 간 DTO는 합치지 않으며 Location과 비교 기준 Pastor는 이번 통합 대상이 아니다.
- 개선 후에는 보존할 계약과 실제 변경점을 함께 요약하고, 대상 기능의 관련 테스트 및 빌드로 회귀를 확인한다.
