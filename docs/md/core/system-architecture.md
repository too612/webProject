# 시스템 아키텍처 기준

## 목적

이 문서는 프로젝트의 구조적 기준을 정의합니다. 기능을 만들 때 가장 먼저 읽어야 하는 문서입니다.

## 기본 구조

- 백엔드: src/main/java/com/main/app
- 프론트: frontend/src
- 현재 기준 도메인: `official`
- 현재 기준 기능: `official/about/pastor`
- 향후 확장 시, 다른 대분류는 `official` 구조를 복제해 확장합니다.

## 기준 구현

새 기능을 만들기 전 `official/about/pastor`의 실제 파일 배치와 호출 흐름을 먼저 확인합니다.

- 백엔드: `official/about/pastor/{Feature}Controller.java`, `{Feature}Service.java`, `{Feature}Mapper.java`, `dto/`
- mapper: `src/main/resources/mapper/official/about/pastor/{Feature}Mapper.xml`
- 프론트: `frontend/src/official/about/pastor/{feature}Page.tsx`, `Hook.ts`, `Api.ts`, `Model.ts`
- 상세 복붙 템플릿: [official-domain-guide.md](../official/official-domain-guide.md)

## 외부 서비스 자격증명

- YouTube API 키와 Gmail 앱 비밀번호는 로컬 개발과 운영 모두 환경변수 `YOUTUBE_API_KEY`, `MAIL_PASSWORD`로 주입합니다. 설정 파일에 실제 값이나 비밀값 기본값을 추가하지 않습니다.
- 실행하는 IDE의 환경변수 설정 또는 배포 환경의 비밀정보 저장소에서 등록합니다. Spring Boot는 `.env` 파일을 자동으로 읽지 않으므로 파일 생성만으로 설정됐다고 판단하지 않습니다.
- 메일 계정은 `MAIL_USERNAME`, 발신 주소는 `APP_MAIL_FROM`으로 설정합니다. 운영에서는 기존 DB, CORS, 메일 서버 환경변수도 함께 등록해야 합니다.
- 두 자격증명이 누락되면 해당 설정을 사용하는 빈 초기화가 실패할 수 있습니다. 실제 값 대신 빈 값이나 임의 값을 넣어 정상 연동된 것으로 간주하지 않습니다.
- 공개 저장소에 기록된 기존 YouTube 키와 Gmail 앱 비밀번호는 계정 소유자가 폐기·재발급해야 합니다. 기본값 제거는 과거 Git 이력을 지우지 않습니다.
- YouTube API 키는 YouTube Data API로 사용 범위를 제한하고 서버 실행 환경에 맞는 제한을 적용합니다. 요청 URL이나 외부 API 예외 메시지에는 키가 포함될 수 있으므로 로그에 출력하지 않습니다.

## 보안 기준

- 인증/인가 기본값은 **차단(fail-closed)** 입니다. 공개 경로(`/`, 정적 자산, `/api/auth/**`, `/api/common/chatbot/**`, `/data/**`)만 허용하고 `/api/**`는 세션 인증을 요구하며, 그 외 경로는 모두 차단합니다.
- 공개 홈페이지(official)는 **읽기(GET)만** 비로그인에게 열려 있습니다: `/api/official/**`, `/api/common/article/**`, `/api/common/files/**`, `/api/common/comment/**`, `/api/common/corp/getInfo`, `/api/menu/**`. ERP·마이페이지·시스템·커뮤니티(`/api/community/**`)·인사 팝업은 공개하지 않습니다.
- 첨부 다운로드·파일 목록(`/api/common/files/**`)과 게시판별 다운로드 API, 댓글 목록(`GET /api/common/comment`)은 pgmId/refId·파일 ID 만으로 조회되므로, 비로그인 요청은 `PublicContentAccessGuard` → `AttachmentService.isPubliclyDownloadable*` 검사를 통과해야 내용이 내려갑니다. 공개 도메인은 `post`, `sermon`, `history`, `pastor` 이며, 게시글(`com_post.is_secret`)·설교(`official_sermon.is_secret`) 첨부·댓글은 비밀글이 아닌 경우에만 공개합니다(비밀글·삭제·미존재 원본의 첨부는 404, 목록·댓글은 빈 목록). 즉 비회원이 비밀번호로 비밀글을 열람하더라도 첨부 다운로드는 로그인이 필요합니다. 로그인 사용자는 기존과 동일하게 전체 첨부·댓글에 접근합니다.
- official 게시판의 작성/답글 폼 조회(`GET .../write`, `.../reply`)는 게시글 원본(비밀번호 포함)을 반환하므로 공개 조회에서 제외하고 로그인 세션을 요구합니다.
- 개발 편의를 위한 전체 허용은 `dev` 프로파일 + `app.security.dev-permit-all=true` 조합에서만 동작합니다. 운영 배포 시 `SPRING_PROFILES_ACTIVE=prod` 를 지정해야 하며, prod 프로파일은 이 값을 무시합니다.
- `dev` 전체 허용 모드에서도 **등록·수정·삭제(POST/PUT/PATCH/DELETE) 요청은 로그인 세션을 요구합니다.** 공개 경로(`/api/auth/**`, `/api/common/chatbot/**`)만 예외이며, official 게시글·교역자 정보·이미지 등록 API도 이 규칙으로 보호됩니다. 따라서 등록 기능은 프로파일과 무관하게 항상 로그인 후에만 동작합니다. 댓글 등록·추천(`POST /api/common/comment/**`)도 같은 규칙을 따르므로 비로그인 댓글은 지원하지 않습니다.
- `dev` 전체 허용 모드에서도 **등록·수정·삭제(POST/PUT/PATCH/DELETE) 요청은 로그인 세션을 요구합니다.** 공개 경로(`/api/auth/**`, `/api/common/chatbot/**`)만 예외이며, official 게시글·교역자 정보·이미지 등록 API도 이 규칙으로 보호됩니다. 따라서 등록 기능은 프로파일과 무관하게 항상 로그인 후에만 동작합니다.
- CSRF는 세션 쿠키 인증에 맞춰 활성화되어 있습니다. 서버는 `XSRF-TOKEN` 쿠키를 발급하고, 프론트는 `X-XSRF-TOKEN` 헤더로 전송합니다. `axios` 인스턴스(`common/api/api.client.ts`)를 사용하면 자동 처리되며, `fetch` 로 직접 POST/DELETE 하는 경우 `withCsrfHeaders()` 를 사용합니다. 토큰이 없으면 `GET /api/auth/csrf` 로 선발급합니다.
- 업로드 파일(`/data/**`)은 공개 이미지 확장자만 정적 서빙합니다. 문서 파일은 인증이 필요한 다운로드 API로만 접근할 수 있습니다.
- 세션의 계정 사용 여부·잠금과 서비스 진입 허용은 매 요청에서 DB로 재검증합니다. 비활성·삭제·잠금 계정은 세션을 폐기하고 조회 실패는 503으로 처리합니다. 역할 목록은 `app.security.session.revalidate-ms`(기본 60초) 주기로 갱신합니다.
- 백엔드에서 현재 로그인 사용자의 이름·연락처·직급이 필요하면 `UserService.requireCurrentUser(request)`를 사용합니다. 세션 사용자와 도메인의 기관·사업장 범위를 확인하고 활성 계정을 조회하며, 결과는 해당 요청에서만 재사용합니다. 인사정보에 연결되지 않은 사용자의 직급·직위는 null입니다. `/api/auth/me`의 기존 응답 필드는 변경하지 않습니다.
- 기관·사업장은 `TenantDomainService.requireCurrentScope()`로 조회하고, 요청 IP는 현재 `HttpServletRequest`에서 확인합니다. 프록시 전달 헤더는 신뢰 프록시 설정을 검증하기 전 임의로 신뢰하지 않습니다. 사용자 상세 조회에는 `sys_user`, `hrm_person`, `com_code`가 필요합니다.
- 평문 비밀번호 로그인 호환은 `app.security.allow-plaintext-password` 로 제어하며 운영 기본값은 `false` 입니다. dev 프로파일에서만 `true` 로 두고, 로그인 성공 시 BCrypt 로 자동 승격합니다.
- prod 프로파일은 세션 쿠키에 `Secure` 를 적용합니다(`APP_SESSION_COOKIE_SECURE`, 기본 `true`).
- 인가 규칙은 회귀 테스트로 고정합니다. `SecurityAuthorizationTest`(fail-closed: 비로그인 API 401 JSON, CSRF 없는 변경 403, 비공개 경로 차단), `DevModeWriteAuthorizationTest`(dev 허용 모드에서도 변경 요청은 401), `PublicReadAuthorizationTest`(공개 홈페이지 GET 허용·비공개 영역 401·비공개 첨부 404), `AttachmentPublicAccessTest`(공개 도메인/비밀글 첨부 판별), `StaticResourceRuleTest`(`/data/**` 이미지 확장자만 공개)를 보안 설정 변경 시 함께 실행합니다.

## 로그인 전후 요청·세션 정보

현재 구현은 `sessionMap`이나 `request.getMap()`을 제공하지 않습니다. 기관·사업장은 `TenantScope`, 로그인 사용자는 `UserDto.CurrentUser`로 구분하며, 요청 속성과 HTTP 세션의 보관 기간도 다릅니다.

### 로그인 전: 도메인과 현재 요청

- 범위가 필요한 서비스는 [TenantDomainService](../../../src/main/java/com/main/app/common/tenant/TenantDomainService.java)의 `requireCurrentScope()`를 호출합니다. 현재 요청의 서버 이름을 정규화한 뒤 활성·미삭제 `com_corp.domain_name`에서 `tenant_id`, `branch_id`를 찾고, 결과를 **해당 요청 속성**에 재사용합니다. 등록되지 않은 도메인은 실패하며 기본 기관·사업장으로 대체하지 않습니다.
- 일반적인 도메인 접속만으로 범위를 세션에 저장하지 않습니다. 범위를 실제로 요청하는 경로에서 해석하므로 모든 공개 API가 자동으로 범위 검사되는 것은 아닙니다. [TenantRequestFilter](../../../src/main/java/com/main/app/common/tenant/TenantRequestFilter.java)는 존재하지만 현재 전역 등록된 필터로 가정하지 않습니다.
- 로그인 전에는 로그인 사용자 정보가 없습니다. 계정 찾기 인증코드 발급은 예외적으로 세션을 사용하며, 코드와 만료 시각을 사업장 범위에 연결합니다. `/api/auth/check`와 `/api/auth/me`는 `getSession(false)`로 기존 세션만 읽습니다.
- IP는 세션의 고정값이 아니라 **현재 요청의** `request.getRemoteAddr()`로 받습니다. 프록시 환경에서는 서버의 신뢰 프록시 설정을 먼저 확인하며, 클라이언트가 보낸 전달 헤더를 임의로 신뢰하지 않습니다.

#### 로컬 테스트 로그인

- 개인 PC의 `dev` 단독 프로파일에서는 테스트 로그인이 기본 활성화되고 백엔드는 `127.0.0.1`에 바인딩된다. 테스트 로그인 활성화 시 로컬 바인딩 또는 localhost/127.0.0.1 PostgreSQL URL이 아니면 백엔드 기동을 거부한다. 운영 프로파일에서는 테스트 API를 등록하지 않는다.
- 일반 개발 서버와 localhost의 5173 포트 Vite 서버를 실행하고 `http://localhost:5173/testLogin.do`로 접속한다. 기관을 선택한 후 사용자 로그인 또는 건너뛰기를 선택한다. 사업장 변경은 기존 인증 세션을 무효화하며, 활성 사업장은 요청마다 다시 검사한다.
- 설정 변경 후 실행 중인 백엔드는 재시작해야 한다. 테스트 로그인을 사용하지 않거나 원격 DB에 연결해야 하는 개발 환경에서는 `APP_TEST_LOGIN_ENABLED=false`를 지정한다. 외부에서 개발 서버에 접속해야 한다면 테스트 로그인을 비활성화한 후에만 `SERVER_ADDRESS`를 별도로 지정한다.
- 이 기능은 비밀번호 없이 사용자를 선택하고 해당 계정으로 쓰기도 수행할 수 있다. 개발 DB에 실제 데이터가 있으면 변경에 주의하고 사전에 백업한다. 로컬 주소 검사는 SSH 터널·포트 전달로 연결된 원격 DB인지 또는 DB의 용도를 증명하지 못한다. 공유·클라우드·운영 DB에 연결하지 않도록 실행 환경과 DB 계정의 권한을 별도로 확인한다. 같은 PC의 다른 프로그램에 대해서도 완전한 보안 경계가 아니다.
- 같은 브라우저의 탭은 서버 세션 쿠키를 공유한다. 다른 탭에서 사업장이나 사용자를 전환하면 기존 탭에 표시된 사용자·권한이 오래될 수 있으므로, 다른 탭을 닫거나 새로고침한 뒤 사용한다.
- 사용자 목록에는 선택한 사업장의 모든 계정을 표시한다. 비활성·잠금·삭제 계정은 상태를 표시하고 선택할 수 없으며, 테스트 로그인도 일반 세션의 계정 상태 검사를 우회하지 않는다.
- 기관과 사용자 목록은 검색 결과의 전체 건수에 따라 페이지를 표시하며, 페이지당 30건이다. 페이지 이동 시 마지막으로 검색한 조건을 유지한다.
- 테스트 모드에서는 개발용 전체 허용 설정을 적용하지 않는다. 다만 이 프로젝트의 모든 업무 API에 프로그램별 서버 인가가 적용된 것은 아니므로 메뉴·버튼 테스트를 전체 서버 권한 검증으로 해석하지 않는다. 운영 대리 접속은 구현·활성화된 기능이 아니며, 별도 인증과 감사 설계가 필요하다.

### 로그인 후: 세션과 사용자 조회

- [AuthController](../../../src/main/java/com/main/app/common/auth/AuthController.java)는 도메인 범위의 계정 인증에 성공하면 세션 ID를 교체하고 `auth.tenantScope`, `userId`, `userName`, `loginUser`를 세션에 저장합니다. `loginUser`에 저장하기 전에 비밀번호를 지웁니다. 이는 로그인 시점의 정보이므로 최신 사용자 상세정보의 기준으로 사용하지 않습니다.
- 일반 로그인과 로컬 테스트 로그인은 인증 성공 시 직접 세션 ID를 교체합니다. 복원된 인증에 의한 중복 교체는 사용하지 않으므로, 새 로그인 방식도 인증 성공 시 세션 ID를 교체해야 합니다.
- [SessionAuthenticationFilter](../../../src/main/java/com/main/app/common/config/SessionAuthenticationFilter.java)는 저장된 범위와 현재 요청 도메인을 비교하고 일치할 때 세션 인증을 복원합니다. 범위가 다르면 403을 반환하며, 범위가 없는 기존 로그인·복구 세션은 무효화합니다. 계정과 서비스 권한은 매 요청에, 역할은 설정된 주기로 재검증합니다.
- 이름·전화번호·사번·직급·직위 등 최신 사용자 정보가 필요하면 [UserService](../../../src/main/java/com/main/app/common/auth/UserService.java)의 `requireCurrentUser(request)`를 사용합니다. 세션 사용자와 도메인 범위를 확인하고 활성 `sys_user`를 조회하며, 같은 사업장의 미삭제 `hrm_person`과 사용 중인 `com_code`를 연결합니다. 사용자 미존재·비활성은 오류이고 인사 연결이나 해당 코드가 없으면 직급·직위 값은 null일 수 있습니다. 결과는 세션이 아닌 **해당 요청에서만** 캐시됩니다.
- `/api/auth/check`는 인증 상태와 서비스별 허용 여부를, `/api/auth/me`와 로그인 응답은 기존 사용자·역할·권한과 서비스별 허용 여부를 제공합니다. 서비스별 API와 ERP 인사 팝업은 해당 허용 여부를 요구하며 기존 프로그램별 권한과 별개입니다. 공용 게시물·첨부·댓글 API 및 정적 파일은 서비스별 권한으로 분류되지 않으므로 이 설정만으로 모든 데이터 접근이 제한되는 것은 아닙니다. 로그아웃은 기존 세션을 무효화합니다. 프론트는 보호 작업공간 진입, 헤더 경로 변경 및 창 포커스 시 최신 권한을 확인하며 확인 실패 시 바로가기를 숨기고 재시도를 표시합니다.

### 업무 코드에서 사용

서비스에서 검증된 범위를 가져와 기존 도메인 Mapper에 명시적으로 전달합니다. SQL의 각 업무 테이블 및 JOIN에도 범위와 필요한 삭제 조건을 적용합니다. 클라이언트가 보낸 기관·사업장 ID나 세션에 복사된 사용자 정보를 신뢰해 범위를 결정하지 않습니다.

```java
TenantScope scope = tenantDomains.requireCurrentScope();
mapper.getInfo(scope, search);

// 로그인 사용자 상세가 필요한 요청에서
UserDto.CurrentUser user = userService.requireCurrentUser(request);
String actor = user.userId();
String ip = request.getRemoteAddr();
```

Mapper의 `scope` 파라미터를 `@Param("scope")`로 선언하고 XML에는 예를 들어 `tenant_id = #{scope.tenantId}`와 `branch_id = #{scope.branchId}`를 바인딩합니다. 자동 SQL 필터나 전역 Map 주입은 없으므로 개별 쿼리의 범위 적용을 확인해야 합니다. HTTP 요청이 없는 스케줄러·배치는 요청 세션을 사용하지 않고 검증된 범위를 명시적으로 전달해야 합니다.

현재는 일부 업무만 전환됐습니다. 공통 메뉴, 게시물·파일의 다른 직접 조회 경로와 정적 파일 URL까지 격리하기 전에는 전체 다기관 운영이 가능하다고 간주하지 않습니다. 진행 상태는 [기관·사업장 데이터 운영 기준](./tenant-data-policy.md)을 따릅니다.

## 기관·사업장 코드 정리 현황

공통에서는 요청 도메인과 사용자 정보를 제공하고, 업무 SQL은 기능별 Mapper에서 범위를 명시적으로 바인딩합니다. `TenantRequestFilter`는 현재 전역 등록된 것으로 가정하지 않습니다. 공통 메뉴 서비스는 전역 컨트롤러 처리에도 사용되므로 미등록 도메인과 공개 API 영향 확인 전 일괄 전환하지 않습니다. 실제 전환·미전환 경로는 [기관·사업장 데이터 운영 기준](./tenant-data-policy.md)을 따릅니다.

| 구분 | 현재 호출·역할 | 정리 시 확인 사항 |
|---|---|---|
| 인사 발령·겸직 | `PersonnelMoveService`와 발령 적용은 기존 `PersonnelMoveMapper`를 사용합니다. `ScopedAssignmentMapper`, `ScopedConcurrentMapper`는 현재 운영 Java 호출처 없이 별도 DB 테스트가 있습니다. | 번호 발급, 버전·잠금, 적용과 감사 동작이 달라 단순 대체하지 않습니다. |
| 연혁 | `HistoryService`는 `ScopedHistoryMapper`를 사용합니다. 기존 `HistoryMapper`는 레거시 원본 테이블용입니다. | 원본 이관·감사 보존과 신규 테이블의 잠금·차이 저장을 유지해야 합니다. |
| 권한 | `PermissionService`는 `PermissionMapper`와 기존 역할 테이블을 사용합니다. `ScopedPermissionMapper`는 다른 권한 테이블에 대한 별도 테스트 구현입니다. | 역할 데이터 기준과 합산 규칙이 달라 운영 데이터 확인 없이 합치지 않습니다. |
| 코드 | `CodeMapper`는 고정 예시 목록이고 `ScopedCodeMapper`는 사업장별 `com_code` CRUD입니다. | 응답 모델과 데이터 원천이 달라 서로 바꿔 쓸 수 없습니다. |
| 스케줄러 | `SchedulerManager`는 기존 스케줄러입니다. `ScopedSchedulerRegistrar`·`ScopedSchedulerExecutor`는 자동 등록되지 않은 별도 구현입니다. | HTTP 세션이 없는 작업의 범위, 등록·잠금·이력·권한과 이관 방식을 결정한 뒤 전환합니다. |
| 게시물·파일·댓글 | 공통 API는 요청 도메인 사업장을 적용하고 쓰기에 인증 사용자와 요청 IP를 사용합니다. 여러 도메인이 같은 데이터를 참조하며, 설교 Mapper는 현재 DDL에 없는 `official_sermon`을 참조합니다. | 다른 게시물·검색 경로와 정적 파일 URL의 범위, 첨부·댓글 및 권한 계약을 별도로 확인합니다. |

위는 호출 관계를 기준으로 한 정리 후보이며 파일 삭제·이동 승인이나 전체 SQL 격리 완료를 의미하지 않습니다.

## 백엔드 규칙

- 기능 폴더는 역할 기반 하위 폴더를 만들지 않습니다.
- 기본 형식:
  - {Feature}Controller.java
  - {Feature}Service.java
  - {Feature}Mapper.java
  - dto/{Feature}Dto.java
  - dto/{Feature}Request.java
- MyBatis XML은 mapper 경로에 같은 도메인 구조로 둡니다.
- namespace는 Java Mapper 전체 경로와 1:1로 맞춥니다.

## 프론트 규칙

- 신규 기능은 Page / Hook / Api / Model 구조를 기본으로 합니다.
- URL 단위 화면은 List / View / Write 구조를 우선합니다.
- 공통 기능은 frontend/src/common 안에서 재사용합니다.

### 관리 범위와 파일 생성 기준

- 전역 UI 기반은 `common/ui`의 기존 컴포넌트를 우선 재사용합니다. 여러 도메인의 실제 소비 요구와 도메인 중립 계약이 확인될 때 `common`으로 승격하며, 향후 사용 가능성만으로 공통 모듈을 만들지 않습니다.
- 한 화면에 종속된 패널은 해당 기능 폴더에서 관리합니다. 독립적인 상태·수명주기·렌더링 책임이 있으면 컴포넌트를 분리하되, 분리할 때마다 Hook / Api / Model / CSS 파일을 기계적으로 생성하지 않습니다.
- 화면 전용 타입·상수·순수 정책 및 계산 함수는 기존 기능 Model에 우선 모읍니다. 책임이 명확히 달라지거나 별도 소비·검증 경계가 필요한 경우에만 추가 파일로 분리합니다. React 훅·DOM 측정·브라우저 저장소 접근 같은 부수효과는 Model에 넣지 않습니다.
- 데이터 원천이 같아도 조회 화면과 편집 화면의 계약이 다르면 각 응답 모델을 유지합니다. 같은 테이블을 사용한다는 이유만으로 서로 다른 기능의 DTO/API를 통합하지 않습니다.

### 스타일 배치 기준

- 컴포넌트의 단순 스타일은 기존 Tailwind 클래스와 공통 토큰을 우선 사용합니다. 복잡한 선택자·스크롤 상태·안전영역·외부 라이브러리 스타일 등 별도 CSS로 관리할 이유가 있으면 `frontend/src/styles` 하위에 실제 적용 범위를 드러내는 이름으로 배치합니다.
- 화면 전용 CSS는 해당 컴포넌트에서 import하고 도메인/기능 접두어로 선택자 범위를 제한합니다. `styles`에 위치한다고 전역 공용 스타일이 되는 것은 아니며, 일반 CSS는 import 후 전역 선택자로 동작하므로 접두어로 충돌을 방지합니다.
- 전역 기반과 토큰은 `global.css`, 레이아웃은 `styles/layouts`, 도메인 스타일은 기존 도메인 CSS의 책임을 유지합니다. 기존 import 순서·workspace 선택자 범위는 [작업공간 스타일 기준](./workspace-layout.md#스타일과-검증)을 따릅니다.
- 이 기준은 신규 파일과 직접 정리하는 범위에 적용합니다. 기존 파일을 규칙 통일만을 위해 일괄 이동하거나 기능별 빈 파일을 추가하지 않습니다.

## CRUD / 삭제 규칙

- 조회: getInfo
- 생성: setCreate
- 수정: setUpdate
- 삭제: delRemove
- 삭제는 물리 삭제가 아니라 소프트 삭제를 사용합니다.
- 기본 정책: is_deleted = TRUE, is_active = FALSE

## 레거시 규칙

- import/namespace 참조가 0건이면서 빌드가 통과해야 삭제합니다.
- 역할 기반 빈 폴더(controller, service, mapper)를 만들지 않습니다.
