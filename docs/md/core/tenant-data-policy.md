# 기관·사업장 데이터 운영 기준

## 목적과 적용 범위

별도 재설계 이관 이력과 그 이력을 사용한 기존 이관 SQL은 폐기했습니다. 운영 DDL·기준 seed와 업무 이력은 유지합니다. 기관 연혁은 아래의 이력 테이블 없는 범위 지정 이관으로 대체했습니다. 다른 운영 데이터의 이관은 원본 범위·감사 근거·중복 처리·롤백을 별도로 확인해야 합니다.

하나의 애플리케이션과 DB를 여러 기관과 사업장이 사용하되, 데이터와 권한을 기관·사업장별로 분리하기 위한 설계 기준입니다. 컬럼의 이름·타입·배치와 복합키 기본 형식은 [컬럼 표준](./column-standard.md)을 따릅니다.

이 문서는 목표 설계입니다. 문서 작성만으로 현재 DB, 인증·권한, 파일 또는 AI 검색이 다기관 구조로 전환된 것은 아닙니다. 실제 테이블과 관리자 화면은 영향 분석과 이관 계획을 수립한 후 별도 작업으로 구현합니다.

> **문서 범위:** 아래에는 장기 설계 원칙과 개별 전환·배포에 관한 상태성 기록이 함께 있습니다. 절차·상태를 실행에 사용할 때는 대상 SQL, 실제 구현 및 기준일이 있는 조사 문서를 다시 확인합니다. 이 문서의 정책 기술만으로 운영 반영이나 전체 격리 완료를 뜻하지 않습니다.

## 기관·사업장·도메인 기준

- 기관과 사업장의 기준 행은 [com_corp](../../table/com_corp.sql) 하나로 관리합니다. `(tenant_id, branch_id)`가 PK이며, 기관·사업장·도메인을 별도 정의 테이블로 나누지 않습니다.
- 각 활성 범위의 `domain_name`을 전역 유일한 소문자 ASCII 호스트명으로 관리합니다. 포트·경로·와일드카드는 저장하지 않고, 국제화 도메인은 IDNA ASCII로 정규화합니다. 도메인이 아직 연결되지 않은 범위는 `domain_name`을 NULL로 둘 수 있습니다.
- 요청 호스트는 [TenantDomainService](../../../src/main/java/com/main/app/common/tenant/TenantDomainService.java)를 통해 `tenant_id`, `branch_id`로 해석합니다. MyBatis 조회·수정과 첨부파일 접근은 이 검증된 범위를 조건으로 사용하고, 클라이언트가 보낸 범위 값을 신뢰하지 않습니다.
- 기관·사업장 등록 스크립트는 현재 저장소에 없습니다. 과거 등록 절차를 마련할 때는 확인된 `tenant_id`, `branch_id`, `domain_name`, 기관명, 사업자등록번호, 대표자, 작업자를 명시하고 도메인 중복과 필수 정보 누락을 검증해야 합니다.
- [도메인 매퍼 테스트](../../../src/test/java/com/main/app/common/tenant/TenantDomainMapperDatabaseTest.java)는 별도 임시 PostgreSQL DB에서 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`를 설정해 실행합니다. 운영·공유 개발 DB는 테스트 대상으로 사용하지 않습니다.

## 기관 기준 데이터

- `com_corp`는 하나의 행으로 기관·사업장 식별, 도메인 매핑, 기관 표시 정보를 함께 관리합니다. 별도의 `corp_id`와 `corp_number`는 사용하지 않으며, 식별과 하위 데이터 구분에는 `(tenant_id, branch_id)`를 사용합니다. 업무 테이블에서 `com_corp`로 향하는 외래키는 두지 않습니다. 도메인 확인과 데이터 범위 제한은 애플리케이션에서 수행해야 합니다.
- [기준 seed](../../table_seed/com_corp_seed.sql)는 `(1, 1)` 기준 행만 적재하며 기관의 실제 호스트를 `church_domain`으로 입력받습니다. 이는 저장소 기준 seed일 뿐 운영 데이터 백업이나 다른 범위의 기본값이 아닙니다.
- [기준 seed 테스트](../../../src/test/resources/sql/com_corp_seed_test.sql)는 빈 임시 DB에서 실행합니다. 운영·공유 개발 DB에서는 실행하지 않습니다.

## 이관·전환 기록

다음 항목은 대상별 이관, seed 및 배포 검토 기록입니다. 일반 정책이나 현재 배포 승인으로 해석하지 않습니다. 기록에 등장하는 일부 이관 SQL·fixture는 현재 저장소에 없으므로, 경로가 본문에 남아 있어도 실행 가능한 파일로 간주하지 말고 실제 파일과 구현을 확인합니다.

### 기관 연혁 데이터 전환

- [연혁 연도](../../table/org_history_year.sql)와 [연혁 사건](../../table/org_history_event.sql)은 동일 사업장의 복합 FK로 연결합니다. 기존 연도·사건 ID, 내용, 이미지 경로와 등록·수정 감사 값을 보존합니다. 데이터의 용도에 따라 기존 사용 여부와 정렬 값도 유지합니다.
- [기존 연도](../../table/com_history.sql)와 [기존 사건](../../table/com_history_event.sql)도 기관·사업장 컬럼과 복합 PK를 사용하고 사건은 같은 사업장의 연도를 참조합니다. `(1, 1)` 기관·사업장과 이 두 테이블을 먼저 만들고 [연도 기준 seed](../../table_seed/com_history_seed.sql), [사건 기준 seed](../../table_seed/com_history_event_seed.sql) 순으로 실행합니다.
- 위 seed는 운영 데이터 백업이 아닙니다. `reg_*`/`upd_*` 원본 컬럼을 보존하면서 표준 감사 컬럼에는 기준 초기값을 넣습니다. 두 종류의 컬럼은 자동 동기화되지 않습니다. 시퀀스는 트랜잭션 롤백 대상이 아니므로 seed 실행 중 쓰기 및 ID 발급을 중지해야 합니다.
- [연혁 기준 seed 테스트](../../../src/test/resources/sql/history_rebuild_seed_test.sql)는 원본 복원용 seed를 빈 임시 DB에서 검증합니다. 이 seed는 새 테이블을 직접 채우지 않습니다. 기준 데이터를 재생성할 때도 seed 적재 후 아래의 범위 지정 이관을 별도로 실행합니다.
- [연혁 서비스](../../../src/main/java/com/main/app/official/about/history/HistoryService.java)는 [HistoryMapper](../../../src/main/java/com/main/app/official/about/history/HistoryMapper.java)로 요청 사업장 범위를 적용하며, 챗봇은 [전용 조회 서비스](../../../src/main/java/com/main/app/common/chatbot/provider/ChatbotHistoryService.java)에서 별도로 조회합니다. API와 챗봇 모두 요청 도메인을 `com_corp`의 범위로 해석합니다. 쓰기 작업자는 요청 본문이 아닌 인증 세션의 `userId`, IP는 서버 요청의 원격 주소를 사용합니다.
- 저장은 기존 연도·사건 ID를 유지하는 차이 반영 방식이며, 빠진 공개 항목은 표준 감사값과 함께 소프트 삭제합니다. 비공개(`use_yn='N'`) 항목은 일반 저장에서 유지하되, 해당 연도 삭제나 전체 삭제에서는 같이 소프트 삭제합니다. 타 사업장·다른 부모·삭제된 ID 및 중복 ID는 거부합니다. 응답 ID는 bigint 정밀도 손실을 막는 문자열입니다.
- 모든 쓰기는 활성 `com_corp` 행을 `FOR UPDATE`로 잠그므로 빈 연혁도 같은 사업장의 다른 저장과 직렬화됩니다. 별도 버전 기반 낙관적 잠금은 아니며, 여전히 유효한 ID를 사용하는 동시 편집은 나중에 완료된 저장이 우선합니다.
- 미삭제 연도만 `live_year_no` 생성 컬럼으로 유일성을 검사합니다. 유일성 제약을 트랜잭션 종료 시 검사하므로 삭제한 연도의 재등록과 기존 두 연도의 연도값 교환을 지원합니다. 실제 배포 전 반드시 최신 연도 DDL 또는 아래 이관 SQL의 제약 업그레이드를 적용합니다.
- 이미지 JSON은 파서로 처리하여 쉼표·따옴표가 든 경로도 보존합니다. 편집 시 숫자 첨부 ID와 레거시 경로를 함께 유지합니다. 첨부 조회·삭제는 같은 사업장의 `history` 파일만 허용하며 다른 항목이 사용하는 이미지는 삭제하지 않습니다. 첨부 삭제 오류는 삼키지 않고 연혁 변경을 롤백합니다. 기존 참조가 이미 유실·삭제된 경우는 경고를 남깁니다.

#### 배포 전 이관과 기존 테이블 제거 판단

다음 절차는 과거 검토 기록입니다. 본문에 언급된 `history_scope_migration.sql`과 이관 SQL fixture는 현재 저장소에 없으므로 이 절차를 그대로 실행하지 않습니다.

1. 연혁 API·챗봇 쓰기와 ID 발급을 중지하고 기존 두 테이블 및 첨부 메타데이터·실제 파일을 백업합니다. 운영 원본의 범위·등록/수정/삭제 감사값이 이미 확인되어 있어야 합니다. 저장소 DDL과 다른 운영 컬럼을 임의로 추정하거나 감사값을 만들어 넣지 않습니다.
2. `com_corp`와 최신 신규 연도·사건 DDL을 준비합니다. 이미 앞선 초안 테이블이 있다면 다시 생성하지 않습니다. 과거 계획의 `history_scope_migration.sql`은 연도 유일성 제약도 트랜잭션 안에서 업그레이드하도록 설계되었습니다.
3. 과거 절차에는 저장소 루트에서 사업장별 `psql` 명령으로 이관 SQL을 실행하는 단계가 있었으나, 해당 SQL은 현재 저장소에 없습니다. 이 기록만으로 이관을 실행하지 않습니다.
4. 이관은 원본 ID·이미지 JSON·사용 여부·정렬·표준 감사·삭제 메타데이터를 그대로 복사하고 건수와 각 행을 대조합니다. 고아 사건, 삭제 연도 밑의 미삭제 사건, 잘못된 이미지 배열, 빈 원본, 잘못된 범위, 재실행은 거부합니다. 시퀀스는 전체 신규 데이터와 기존 발급 상한보다 커지며 `ALTER SEQUENCE RESTART`를 사용해 실패 시 함께 롤백합니다.
5. 각 도메인에서 조회·저장·삭제와 첨부 접근을 확인한 뒤 쓰기를 엽니다. 이 작업에서는 운영 DB에 이관이나 DROP을 실행하지 않았습니다.
6. **기존 `com_history`·`com_history_event`와 원본 seed는 아직 제거하지 않습니다.** 런타임 서비스에서는 사용하지 않지만 이관 원본·기준 seed 복원 및 원본 `reg_*`/`upd_*` 보존에 필요합니다. 신규 테이블에는 표준 감사값만 옮기므로 레거시 원본 컬럼은 백업과 기존 테이블에 남습니다. 사용하지 않는 구형 History Java/XML Mapper는 제거했으며, 현재 화면은 신규 `HistoryMapper`를 사용합니다.
7. 실제 이관 대조, 새 경로의 운영 확인, 외부 참조 조사, 레거시 감사 보존 승인과 백업 복원 연습까지 완료한 후에만 기존 테이블·seed 제거를 별도로 결정합니다. 새 테이블에 쓰기가 시작되면 원본은 최신 사본이 아니므로 앱만 되돌리는 롤백은 금지합니다. 쓰기 중지 후 검증된 역이관 또는 신규 변경분을 포함한 복구 절차가 필요합니다.

- [서비스 DB 테스트](../../../src/test/java/com/main/app/official/about/history/HistoryServiceDatabaseTest.java)는 기존 테이블 없이 실제 신규 DDL·매퍼·서비스 트랜잭션을 검증합니다. 별도 빈 임시 PostgreSQL DB에 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`를 설정하고 `.\gradlew.bat test --tests "com.main.app.official.about.history.*"`를 실행합니다. 실패와 skip이 모두 0인지 확인합니다.
- 과거 이관 SQL fixture는 기존·신규 연혁 DDL을 모두 설치한 빈 임시 DB에서 3개 범위의 동일 bigint ID, 감사값·삭제 상태·이미지 JSON, 시퀀스 비역행과 원본 유지 여부를 검사하도록 작성됐습니다. fixture 파일은 현재 저장소에 없습니다.
- 프론트 회귀는 프론트 폴더에서 `node --test tests\history-identifiers.test.mjs`와 `npm run build`로 검증합니다.

### 행사 일정 재생성 준비

- [행사 일정 DDL](../../table/cal_event.sql)은 범위·삭제·감사 컬럼과 복합 PK를 사용합니다. 공식 행사 일정 조회·등록·수정·삭제와 챗봇 조회는 요청 사업장 범위를 적용하고, 같은 사업장의 활성 공통코드를 연결합니다. 쓰기 작업자는 인증된 사용자, IP는 현재 요청의 원격 주소를 사용합니다.
- `(1, 1)` 기관·사업장과 행사 일정을 만든 후 [행사 일정 seed](../../table_seed/cal_event_seed.sql)를 실행합니다. 기존 데이터의 `INSERT`에 기관·사업장과 표준 삭제·감사 컬럼을 명시해 대상 테이블에 직접 적재합니다. 표준 감사 컬럼은 기준 초기값을 사용하고 레거시 감사 컬럼은 보존합니다. 별도의 기관 확인, 대상 범위 확인이나 삭제 원본 검증은 없으므로 실행 전 직접 확인합니다.
- [행사 일정 seed 테스트](../../../src/test/resources/sql/cal_event_seed_test.sql)는 별도의 빈 임시 DB에서 실행합니다. 행사 구분은 기존 코드와 기준 seed의 `201`을 유지합니다. DDL 주석의 `401`과 불일치하므로 운영 코드 체계 확인 없이 구분값을 변경하지 않습니다. 이 DDL을 운영에 적용하기 전 데이터 이관과 나머지 접근 경로를 확인해야 합니다.

### 레거시 게시판 제외

- `board`는 재생성 대상에서 제외했고 해당 테이블을 사용하는 매퍼 SQL도 제거했습니다. 기존 호출부는 대체 구현이 없어 호출 시 오류가 발생합니다.
- 주일학교·청년부·경조사 챗봇 조회도 대체 데이터가 없어 명시적으로 오류를 발생시킵니다. 설교 챗봇은 화면에서 사용하는 `com_post`를 요청 사업장과 공개 상태로 제한해 별도 조회합니다.
- [기존 게시판 구조 테스트](../../../src/test/resources/sql/board_schema_test.sql)는 이전 DDL을 전제로 한 과거 검증 자료이며 현재 재생성 기준에서는 실행하지 않습니다.

### 댓글 재생성 준비

- [댓글 DDL](../../table/com_comment.sql)은 범위·삭제·감사 컬럼과 복합 PK를 사용합니다. 기존 댓글 ID의 전역 유일성도 유지합니다. 부모 댓글과 게시물의 `pgm_id`·`ref_id` 관계는 DB 외래키가 아니며, 공통 댓글 API에서 요청 사업장 범위를 확인합니다.
- 테스트용 댓글 seed는 제거했습니다. [댓글 구조 테스트](../../../src/test/resources/sql/com_comment_seed_test.sql)는 독립적인 테스트 데이터를 사용합니다. 쓰기 작업자와 IP는 인증된 사용자와 현재 요청에서 가져옵니다.

### 첨부파일 재생성 준비

- [첨부파일 DDL](../../table/com_file.sql)은 범위·삭제·감사 컬럼과 복합 PK를 사용합니다. 기존 파일 ID의 전역 유일성도 유지하여 같은 ID의 원본을 다른 사업장에 중복 복사하지 않습니다. 파일의 `pgm_id`·`ref_id` 및 게시물 대표 이미지와의 논리 관계는 아직 검증되지 않았습니다.
- 게시물과 교역자의 테스트용 첨부 seed를 제거했습니다. 실제 파일과 운영 DB는 변경하지 않았습니다. 기존 파일을 별도로 이관할 때는 범위, 파일 존재 여부, 시간대 및 감사 근거를 확인해야 합니다.
- [파일 구조 테스트](../../../src/test/resources/sql/com_file_seed_test.sql)는 빈 임시 DB에서 독립 테스트 데이터를 사용합니다. 공통 첨부 API는 사업장 범위와 요청의 인증 사용자·IP를 사용합니다. 다른 업무의 직접 참조와 정적 파일 경로는 별도로 검증해야 합니다.

### 게시물 재생성 준비

- [게시물](../../table/com_post.sql), [개정본](../../table/com_post_revision.sql), [AI 청크](../../table/com_post_ai_chunk.sql)는 범위·삭제·감사 컬럼과 복합 PK를 사용합니다. 개정본과 청크는 같은 사업장의 게시물을 참조합니다. 기존 게시물 ID와 UUID, 개정본 ID, 청크 ID의 전역 유일성은 유지합니다. `parent_id`, `group_id`, 대표 이미지 및 댓글의 논리 관계는 아직 검증되지 않았습니다.
- 테스트용 게시물 seed와 게시물 첨부 seed 행은 제거했습니다. [게시물 구조 테스트](../../../src/test/resources/sql/com_post_seed_test.sql)는 독립적인 테스트 데이터를 사용합니다. 공통 게시물 API는 사업장 범위와 인증 사용자·요청 IP를 사용합니다. 다른 게시물·AI 검색 경로는 별도로 검증해야 합니다.

### 계정 데이터 전환

아래 이관 SQL 경로들은 현재 저장소에 포함되어 있지 않습니다. 다음은 이전 설계·검토 기록이며, 이 문서에 남은 파일명이나 조건을 실행 절차로 사용하지 않습니다.

- [사업장별 계정](../../table/sys_user.sql)은 로그인 ID와 이메일을 각각 기관·사업장 내에서 유일하게 관리합니다. 이관한 계정과 새 사업장 계정을 같은 계정으로 취급하지 않으며, 다른 사업장에 비밀번호를 자동 복사하지 않습니다.
- 실제 구형 `users`, `terms_policy`, `user_terms_consent`에 사업장 및 일부 감사 컬럼이 없으면 사업장별 원본을 전제하는 이관 SQL을 그대로 사용하지 않습니다. 범위가 없는 원본 전용 계정 이관 (`../../sys_user_unscoped_migration.sql` ??? ?? ???? ??)은 확인된 단일 사업장, 시간대·오프셋, 원본 사용자와 동의별 실제 등록자 입력이 필요합니다. 대상 `com_corp` 및 역할 테이블은 범위 구조로 별도 이관되어 있어야 하며, 원본에 없는 삭제자·수정자·IP를 추정하지 않습니다. 실제 등록자 증거가 없거나 삭제된 계정이 있으면 이 경로로 이관할 수 없습니다.
- 저장소 기준 데이터를 재생성할 때는 `(1, 1)` 기관·사업장과 인사 seed를 먼저 만들고 [사용자](../../table_seed/sys_user_seed.sql), [약관](../../table_seed/sys_terms_policy_seed.sql), [동의](../../table_seed/sys_user_terms_consent_seed.sql) 순으로 적재합니다. 사용자 seed는 기존 관리자만 유지하고 인사별 계정을 생성합니다. 신규 계정은 `person_`과 사번을 조합한 임시 ID, `.invalid` 이메일, 임의 비밀번호 해시와 비활성 상태를 사용하며 역할이나 동의를 부여하지 않습니다. 실제 ID·이메일·비밀번호·역할과 동의를 확인하기 전에는 활성화하지 않습니다. `pgcrypto`가 필요하며 고정 ID 적재 후 시퀀스 조정이 필요합니다. 이 seed는 운영 데이터 백업이 아닙니다.
- 계정 사용 여부는 `use_yn`, 잠금은 `lock_expires_at`, 삭제는 `is_deleted`로 판단합니다. 기존 `status`는 호환용이며 잠금 만료로 관리자 비활성화를 해제하지 않습니다. 네 서비스 플래그는 기본 `N`이며 신규 가입은 계정만 활성화합니다. 기준 seed 전용 [관리자 업데이트](../../table_seed/sys_user_seed_migration.sql)는 `(1, 1)`의 활성 admin만 허용하고 임시 계정은 변경하지 않습니다.
- 기존 DB에 적용하기 전 백업하고 쓰기를 중지한 뒤 계정 접근 이관 (`../../sys_user_access_migration.sql` ??? ?? ???? ??)을 한 번 실행합니다. 과거 `status='I'`에 잠금 시각이 남은 계정은 비활성과 잠금을 구분할 수 없으므로 실행이 중단됩니다. 계정별 근거를 확인해 수동 정리한 후 다시 실행합니다. 이관은 기존 활성 계정의 `use_yn`만 활성화하고 모든 서비스 플래그는 `N`으로 둡니다. 확인된 사업장·사용자별로 승인된 서비스만 별도 부여하고, 특히 시스템관리 권한은 감사해야 합니다. 기준 seed 전용 관리자 업데이트를 기존 운영 데이터에 일괄 적용하지 않습니다.
- 세 seed 실행 시 확인된 `source_utc_offset_minutes`를 `psql -v`로 지정합니다. 사용자 seed는 `(1, 1)` 전용이므로 약관·동의 seed의 `tenant_id`, `branch_id`도 각각 `1`로 지정해야 같은 기준 데이터를 참조합니다. 동의 seed의 `source_creators`는 남겨진 관리자 동의 ID(`10`, `11`, `12`)를 키로, 확인된 등록자를 값으로 담은 JSON 객체여야 합니다. 등록자 근거가 없으면 임의로 채워 실행하지 않습니다. 역할 seed는 사용자와 역할 seed 이후 실행합니다.
- 시간대 없는 기존 계정 시각은 확인된 UTC 오프셋 분으로 변환합니다. 직접 INSERT는 시간대와 오프셋의 일치 여부를 검사하지 않으므로 실행 전에 모든 시각을 검증합니다. 일광절약시간 전환 등으로 동일 오프셋을 사용할 수 없으면 별도 검증·이관이 필요합니다. 예시 시간대를 운영 기본값으로 가정하지 않습니다.
- 로그인·계정 복구·마이페이지는 도메인으로 확인한 사업장의 `sys_user`를 사용하고, 약관과 동의는 `sys_terms_policy`, `sys_user_terms_consent`를 사용합니다. 세션과 복구 인증은 사업장에 연결하며 기존 범위 없는 세션은 다시 로그인해야 합니다. 2026-12-09 권한 개편은 `sys_user_role`, `sys_role`, `sys_program`을 유지하고 `sys_program_action`, `sys_role_program_action`, `sys_user_program_action`의 액션 허용을 합산합니다. 변경은 `sys_permission_history`에 기록합니다. 별도 definition/assignment 체계는 통합 대상이며 운영 DB 적용 완료를 뜻하지 않습니다. [권한 운영 기준](auth-permissions.md)을 확인합니다.
- 배포 전 실제 데이터와 복원 가능한 백업을 확인하고 기존 사용자·약관·동의 쓰기 및 ID 발급을 중지합니다. 대상 DDL을 설치한 뒤 계정 이관 (`../../sys_user_scope_migration.sql` ??? ?? ???? ??)을 사업장별로 실행합니다. 빈 `sys_user`의 이전 `ins_dt`, `upt_dt` 컬럼은 제거합니다. 이전 이관으로 대상 계정과 이 컬럼이 함께 존재하면 시각 업그레이드 (`../../sys_user_timestamp_upgrade.sql` ??? ?? ???? ??)를 먼저 검토합니다. 모든 대상 행의 식별자와 기존 시각이 원본과 일치하고 전 사업장의 시각에 지정 오프셋이 맞는 경우에만 실행되며, 이후 수정됐거나 다른 출처인 계정은 중단하고 별도로 조사해야 합니다. 확인된 사업장 ID, 원본 시간대와 오프셋, 기존 사번 컬럼 보존 여부를 필수로 지정합니다. 대상이 비어 있지 않거나 참조·시간대가 맞지 않으면 실패합니다. 도메인 매핑과 계정·권한·약관·동의 건수 및 로그인·복구를 확인한 후 새 코드를 배포합니다. 이관 중 사용한 시퀀스 값은 롤백되지 않습니다.
- 기존 `users.created_at`, `users.updated_at`은 `ins_dt`, `upt_dt`와 다른 별도 값일 수 있습니다. 신규 `sys_user`의 표준 시각에는 사용자 의도대로 `ins_dt`, `upt_dt`를 변환해 저장하므로 기존 표준 시각 원본은 기존 테이블과 백업에만 남습니다. 기존 동의의 약관 스냅샷은 **이관 시점의 약관 내용**이며 원래 동의 시점의 내용이라는 증거가 아닙니다. 세 원본 테이블은 백업 복원, 전체 사업장 데이터 대조 및 DB 카탈로그의 FK·뷰·트리거 등 의존성 검증 전에는 삭제하지 않습니다.
- 범위가 있는 원본은 쓰기를 중지한 상태에서 모든 사업장별로 계정 대조 (`../../sys_user_scope_verify.sql` ??? ?? ???? ??)를 실행합니다. 사용자·약관·동의 필드와 이관 시점 스냅샷, 역할 참조를 확인하고 이전 표준 시각과의 불일치 건수, 전체 원본 사업장, FK·뷰·원본 트리거 및 함수 정의의 후보 참조를 출력합니다. 범위가 없는 원본은 이 대조 SQL을 사용할 수 없으며, 전용 이관 SQL이 커밋 전에 필드와 스냅샷을 비교합니다. 두 경우 모두 동적 SQL, 외부 작업, 트리거와 애플리케이션 등 모든 의존성을 별도 조사해야 합니다. 시간대가 다른 사업장은 각각 확인된 값으로 실행하며, 검증 통과 자체가 백업 복원이나 원본 삭제를 승인하지는 않습니다.

### 약관·동의와 프로그램 권한

- 기존 `terms_policy`, `user_terms_consent`는 원본 보존용으로 유지합니다. [동의 테이블](../../table/sys_user_terms_consent.sql)의 약관 스냅샷, 동의·철회 증거와 동일 사업장 FK를 사용합니다. [동의 제약 테스트](../../../src/test/resources/sql/sys_user_terms_consent_contract_test.sql)는 이 계약을 검사합니다.
- [역할](../../table_seed/sys_role_seed.sql), [프로그램](../../table_seed/sys_program_seed.sql), [지원 액션](../../table_seed/sys_program_action_seed.sql), [역할 액션](../../table_seed/sys_role_program_action_seed.sql), [역할 할당](../../table_seed/sys_user_role_seed.sql), [직접 액션](../../table_seed/sys_user_program_action_seed.sql)을 사용합니다. 역할·프로그램·사용자를 해당 연결보다 먼저 적재합니다. 구 `sys_role_program_permission_seed.sql`은 이관 참고용이며 신규 적재에서 제외했습니다. [기준 권한 seed 테스트](../../../src/test/resources/sql/sys_access_seed_test.sql)는 `(1, 1)` 적재 및 다른 범위의 비변경을 확인합니다.
- 계정 이관 (`../../sys_user_scope_migration.sql` ??? ?? ???? ??)은 원본을 보존하며 기준 seed는 운영 데이터 백업이 아닙니다.

### 메뉴 테이블 재생성 준비

- 목표는 모든 테이블을 표준 기관·사업장 구조로 재생성하는 것이다. [메뉴 DDL](../../table/sys_menu.sql)은 기존 이름을 유지하면서 범위·삭제·감사 컬럼, 복합 PK와 부모 메뉴 인덱스를 정의한다. `up_menu_id`는 논리적 계층 값이며 자기참조 FK는 두지 않는다. 같은 경로의 메뉴도 `param`을 그대로 보존하며 경로를 유일키로 취급하지 않는다.
- [메뉴 seed](../../table_seed/sys_menu_seed.sql)는 `(1, 1)` 전용이다. 활성 `com_corp` 행과 `sys_menu`를 준비한 뒤 실행하며, 대상 범위의 메뉴가 비어 있어야 한다.
- 이 seed는 **저장소의 기준 데이터**를 복사하는 것이지 삭제 전 운영 DB의 현재 메뉴를 백업·이관하는 스크립트가 아니다. 메뉴 값과 레거시 감사 컬럼은 보존하고, 표준 감사 컬럼은 기준 초기값으로 적재한다. 원본 데이터·감사값·삭제 상태가 필요한 운영 행은 DROP 전에 별도로 백업·추출하고 대응 관계를 확인해야 한다.
- 기존 `reg_user`, `reg_dtm`, `reg_ip`, `upd_user`, `upd_dtm`, `upd_ip`는 현재 조회 호환을 위해 잠정 보존한다. 이 컬럼과 새 감사 컬럼의 향후 변경 동기화는 구현되지 않았으므로 운영 변경에 사용하지 않는다. 메뉴·시스템·커뮤니티의 기존 조회는 아직 기관·사업장 필터나 삭제 조건이 없으며 메뉴 API·인증·권한과 함께 전환해야 한다. 이 DDL을 적용했다고 다기관 운영을 활성화하지 않는다.
- [메뉴 seed 테스트](../../../src/test/resources/sql/sys_menu_seed_test.sql)는 신규 DDL을 설치한 빈 전용 DB에서 `(1, 1)` 전용 적재, 표준 감사 초기값과 자기참조 FK가 없는 DDL의 적재 동작을 검사한다. 실제 메뉴 탐색·권한의 사업장 범위는 애플리케이션 조회에서 별도로 보장해야 한다.
- seed는 직접 INSERT로 작성되어 있지만, 외래키 선행 순서와 이력 입력값이 있으므로 파일명 순서의 일괄 실행은 보장되지 않는다. 전체 DDL·seed·호출부와 실제 복원 절차를 완성·검증하기 전 운영 DB를 재생성하지 않는다.

### 챗봇 지식과 예배시간 재생성 준비

- [챗봇 지식](../../table/com_chat_knowledge.sql)과 [예배시간](../../table/hrm_worship_time.sql)에 기관·사업장과 공통 삭제·감사 컬럼 및 범위 PK를 추가했다. 챗봇 의도코드는 사업장별로 유일하다. 기존 `reg_*`, `upd_*` 컬럼은 기존 호출부 호환을 위해 잠정 보존하며 이후 변경과 새 감사 컬럼의 동기화는 구현되지 않았다.
- `com_corp`와 두 업무 테이블을 준비한다. `pg_trgm` 확장은 챗봇 지식 DDL보다 먼저 필요하다. [챗봇 지식 seed](../../table_seed/com_chat_knowledge_seed.sql)와 [예배시간 seed](../../table_seed/hrm_worship_time_seed.sql)는 `(1, 1)`의 빈 대상에만 적용한다.
- 각 seed는 기존 저장소 기준 데이터의 업무 내용·ID와 레거시 감사 컬럼을 보존하고, 표준 감사 컬럼은 기준 초기값으로 적재한다. 운영 DB의 현재 데이터를 추출하는 스크립트가 아니므로 DROP 전 데이터·감사 이력의 백업과 복원 계획이 별도로 필요하다.
- 고정 ID 기준 seed를 설치할 때 각 테이블의 공유 시퀀스가 기존 값보다 뒤로 돌아가지 않도록 현재 시퀀스 값과 seed ID 최댓값을 비교한다. 시퀀스 갱신은 PostgreSQL에서 트랜잭션 롤백 대상이 아니므로 seed와 애플리케이션의 쓰기·ID 발급을 중지한 전용 준비 DB에서 실행한다. 기존 실행 중인 DB에 그대로 적용하는 마이그레이션이 아니다.
- [검증 fixture](../../../src/test/resources/sql/scoped_reference_seed_test.sql)는 빈 전용 DB에서 `(1, 1)` 전용 적재, 기준 감사 초기값, 미등록 사업장에 대한 DDL 동작과 기존 시퀀스 값 유지를 검사한다.
- 챗봇 지식·메뉴 추천·직분별 인원 집계와 예배시간 조회·변경은 기관·사업장 범위를 적용한다. 인원 집계는 삭제된 인사·공통코드를 제외하고 같은 사업장의 코드만 연결한다. 예배시간 교체와 삭제는 활성 사업장을 잠근 후 소프트 삭제하며 로그인 작업자와 요청 IP를 기록한다. 공통 메뉴 API와 챗봇의 일부 업무 조회 등은 아직 범위 필터가 없다. 나머지 접근 경로와 인증·권한을 함께 전환하기 전 신규 다기관 운영을 활성화하지 않는다.
- [섬기는 공동체](../../../src/main/resources/mapper/official/training/servicegroup/ServiceGroupMapper.xml)·[셀가족 공동체](../../../src/main/resources/mapper/official/training/cellgroup/CellGroupMapper.xml)는 인사·조직·코드와 중첩 조회에 요청 사업장 범위를 적용한다. 두 화면의 기존 등록·수정·삭제 SQL은 실제 저장이 아닌 임시 구현이므로 데이터 변경 기능으로 간주하지 않는다.
- [공식 첫 화면](../../../src/main/resources/mapper/official/index/OfficialIndexMapper.xml)과 이를 사용하는 챗봇의 게시물·첨부파일 조회는 같은 사업장으로 제한한다. 게시물 대표 이미지가 다른 사업장 파일이거나 삭제된 경우 이미지 ID를 반환하지 않는다. 다만 게시물·파일의 다른 API는 아직 범위 전환이 필요하다.
- 공통 [부서 팝업](../../../src/main/resources/mapper/common/popup/department/DepartmentPopupMapper.xml)과 [직원 팝업](../../../src/main/resources/mapper/common/popup/employee/EmployeePopupMapper.xml)은 요청 사업장의 미삭제 조직·인사·코드만 조회한다. 회귀 DB 테스트는 별도 임시 PostgreSQL과 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`, `TENANT_TEST_SCOPE_TENANT_ID`, `TENANT_TEST_SCOPE_BRANCH_ID`로 지정한 테스트 데이터를 사용한다.
- [조직개편 관리](../../../src/main/resources/mapper/erp/humen/organization/OrganizationMapper.xml)는 기존 서비스·매퍼에서 요청 기관·사업장을 목록·상세·복제·재귀 이동·확정·이력에 전달한다. 조회는 미삭제 행을 사용하고 쓰기는 활성 사업장을 잠근 후 인증된 작업자와 요청 IP를 기록한다. 부서 비활성화는 기존 `use_yn = 'N'` 업무 동작을 유지한다. 삭제된 조직개편일도 기존 날짜 유일 제약 때문에 재사용하지 않는다.
- [조직관리 테스트](../../../src/test/java/com/main/app/erp/humen/organization/OrganizationServiceTest.java)는 별도 PostgreSQL에서 실제 DDL과 세 기관·사업장 데이터를 사용해 동일 키 격리, 복제·수정·롤백·감사 및 사업장별 잠금을 검증한다. 빈 전용 DB에 `"DEV"` 역할과 `pg_trgm`, `pgcrypto`를 준비하고 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`를 명시한 후 `.\gradlew.bat test --tests "com.main.app.erp.humen.organization.OrganizationServiceTest"`를 실행한다. DB 설정이 없으면 해당 통합 테스트는 건너뛰므로 실행 결과를 확인한다.
- [온라인헌금](../../../src/main/resources/mapper/official/about/contribution/ContributionMapper.xml)과 [예배 영상](../../../src/main/java/com/main/app/official/worship/live/LiveService.java)은 고정 계좌·채널 설정을 사용하므로 사업장별 설정 근거 없이 다기관에서 공유하지 않는다.

### 공통코드 전환

- [운영 공통코드](../../table/com_code.sql)를 기관·사업장별 코드의 기준으로 사용합니다. `parent_code`는 논리적 계층 값이며 자기참조 FK를 두지 않습니다. 사용 중지(`use_yn = 'N'`)와 소프트 삭제는 서로 다른 상태입니다.
- [범위 지정 코드 매퍼](../../../src/main/java/com/main/app/system/config/code/ScopedCodeMapper.java)의 조회·등록·수정·소프트 삭제는 같은 운영 공통코드에 적용합니다. 기존 공식 코드 API의 호출 경로는 변경하지 않습니다.

#### 코드·기준정보 값의 참조

- `com_code` 값과 `sys_country`·`sys_country_code`의 국가 값은 공통 기준정보 참조로 취급하며 업무 테이블에서 이들 테이블로 향하는 FK를 두지 않습니다. 코드·국가 컬럼의 의미와 범위는 유지하되, 이관은 FK 생성 순서나 대상 기준정보의 존재에 막히지 않아야 합니다.
- `com_code.parent_code`, `com_comment.parent_comment_id`, `sys_menu.up_menu_id`, `sys_program.parent_program_id`, `sys_program_definition.parent_program_id`는 논리적 계층 관계이며 자기참조 FK를 두지 않습니다. `com_code`의 형식 CHECK, 자기 부모 방지 CHECK와 부모별 이름 UNIQUE는 별도 제약이므로 FK 제거를 이유로 변경하지 않습니다.
- FK가 없는 코드·국가·계층 값은 참조 무결성이 DB에서 자동 보장되지 않습니다. 조회·수정의 업무 범위와 애플리케이션 검증을 유지하고, 이관 전후에 값의 형식·대응·고아 계층을 별도로 확인합니다. 데이터 이관을 막기 위해 FK를 다시 추가하는 후행 스크립트나 테스트를 만들지 않습니다.
- 기존 직원 코드 컬럼의 `varchar(30)`은 별도 타입 표준화 결정 전까지 유지합니다. 코드값 변환이 필요하면 원본 값을 대조하고 별도 정비 대상으로 관리하며, 공백 제거·자의적 매핑·잘라내기로 통과시키지 않습니다.

### 국가코드·인사·조직 기준

- 인사 기본 `hrm_person`과 조직 `hrm_org_reorg`, `hrm_org_dept`, `hrm_org_dept_hist`는 유지합니다. 이번 인사 업무 소스는 겸직·학력·경력·발령을 아래 재설계 테이블로 전환했습니다. 원본 `hrm_concurrent_person`, `hrm_education`, `hrm_career`, `hrm_assignment` 및 기준 seed는 이관·복구 확인 전까지 보존합니다.
- [인사](../../table_seed/hrm_person_seed.sql), [겸직](../../table_seed/hrm_person_concurrent_seed.sql)과 [조직개편](../../table_seed/hrm_reorganization_seed.sql) seed는 2026-01-01 기준으로 구성합니다. 과거 샘플 학력·경력 seed는 비워 두었습니다. 부서 DDL은 `hrm_org_reorg`를 참조하므로 해당 조직개편과 부서를 인사보다 먼저 적재합니다.
- [발령 seed](../../table_seed/hrm_person_assignment_seed.sql)는 본직 인사와 겸직 각각에 2026-01-01 신규임용을 적재합니다. 제공된 인사는 모두 재직으로 설정합니다. 기존 발령 seed 테스트는 이전 데이터 기준이므로 새 seed의 검증으로 사용하지 않습니다.
- [연혁 연도](../../table_seed/org_history_year_seed.sql)와 [연혁 사건](../../table_seed/org_history_event_seed.sql) seed는 기존 기준 행을 새 테이블에 적재합니다. 연도 다음 사건 순서로 실행하고, 원본에만 있는 `reg_*`·`upd_*` 컬럼은 기존 seed에 보존합니다.
- 기존 `sys_country_code`와 기준 seed는 유지합니다. [신규 국가 seed](../../table_seed/sys_country_seed.sql)는 기존 200개 국가의 값과 좌표를 보존하고 `use_yn`을 `is_active`로 변환합니다. 원본에만 있는 감사 컬럼은 기존 seed에 남습니다. 현재 소스에서 국가 관리·선택 API의 기존 테이블 조회는 확인되지 않았으며, 새 발령 국가 검증과 공식 선교 조회는 `sys_country`를 사용합니다.
- `country_code`는 `sys_country` 또는 `sys_country_code`의 직접 FK로 고정하지 않습니다. 두 기준 테이블을 향하던 국가 참조 FK는 제거했으며, 유효한 국가값 확인과 기관·사업장 범위 처리는 애플리케이션 및 이관 검증에서 담당합니다.
- 별도 국가코드·직원·겸직·학력·경력·조직개편 이관 스크립트와 출처 등록은 폐기했습니다. 소스 연결은 실제 운영 데이터 이관의 완료를 뜻하지 않습니다.
- 기존 겸직 API는 [기존 업무 매퍼](../../../src/main/resources/mapper/erp/humen/personnelmove/PersonnelMoveMapper.xml)를 통해 `hrm_person_concurrent`를 사용합니다. 본직 행을 먼저 잠그고 번호를 증가시켜 범위 내 겸직 사번을 발급합니다. 별도 `ScopedConcurrentMapper` 경로를 새로 연결하지 않습니다.

### 스케줄 정책 전환

- 기존 `sys_scheduler_job`, `sys_scheduler_business_hold`, `sys_scheduler_pause`, `sys_scheduler_history` DDL에도 범위·삭제·감사 컬럼과 복합 PK를 추가했고, 일시중지와 실행 이력의 작업 FK는 같은 사업장을 참조합니다. 이들과 공존하도록 [사업장별 작업 정의](../../table/sys_scheduler_definition.sql), [업무 보류](../../table/sys_scheduler_hold.sql), [작업 일시중지](../../table/sys_scheduler_suspension.sql)을 추가했습니다. 기관·사업장 DDL 다음에 작업 정의 → 업무 보류·일시중지 순으로 생성합니다.
- 작업 코드와 보류·일시중지 ID는 기관·사업장 내에서 식별합니다. 일시중지의 작업 FK도 같은 사업장의 정의만 참조합니다. `job_code IS NULL`은 **해당 기관·사업장 안의 전체 작업**만 중지하며 플랫폼 전체 또는 다른 사업장까지 확장하지 않습니다. 신규 등록용 ID 발급과 정책 관리 API는 아직 구현하지 않았습니다.
- 저장소 [기존 작업 기준 seed](../../table_seed/sys_scheduler_job_seed.sql)는 `(1, 1)` 전용입니다. [기존 실행 이력 seed](../../table_seed/sys_scheduler_history_seed.sql)는 별도 이관 경로로, 선행 작업이 존재하는 범위와 확인된 원본 생성 주체 `source_created_by`를 지정합니다. 생성 주체를 확인할 수 없다면 이력을 이관하지 않습니다. 기준 작업의 활성 설정을 보존하므로 기존 또는 신규 실행기를 연결·가동해서는 안 됩니다. 시퀀스는 롤백되지 않으므로 쓰기와 ID 발급을 중지합니다.
- [범위 지정 정책 서비스](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerPolicyService.java)와 [정책 매퍼](../../../src/main/resources/mapper/common/scheduler/ScopedSchedulerPolicyMapper.xml)는 명시한 기관·사업장만 조회합니다. 자동 실행은 활성 사업장·작업 정의 확인 → 업무 보류 → 작업별/사업장 전체 일시중지 → 사용 여부 순으로 판정합니다. 수동 즉시 반영은 활성 사업장 확인 후 업무 보류만 검사하며 작업 정의 유무·사용 여부·일시중지로 차단하지 않습니다. 기간은 시작 포함·종료 제외입니다. 비활성·삭제·없는 기관/사업장은 양쪽 경로에서 거부하고 DB 조회 실패나 결정 누락은 예외로 알립니다.
- 각 정책 판정은 한 SQL 문장의 같은 스냅샷에서 처리하며 MyBatis 캐시를 사용하지 않습니다. 정책 변경 후 동일 트랜잭션·동일 시각에 재검사해도 과거 허용 결과를 재사용하지 않습니다. 다만 판정은 인증·권한 증명이 아니며 정책 변경과 업무 커밋 사이의 경합 방지 계약을 대신하지 않습니다.
- [범위 정책 DB 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerPolicyDatabaseTest.java)는 `"DEV"` NOLOGIN 역할만 준비한 **아무 테이블도 없는 별도 임시 DB**에 `TENANT_TEST_*`를 지정한 뒤 `.\gradlew.bat test --tests "com.main.app.common.scheduler.ScopedSchedulerPolicy*Test"`로 실행합니다. 테스트가 건너뛰어지지 않았는지 확인합니다.
- [기존 스케줄 기준 seed 테스트](../../../src/test/resources/sql/sys_scheduler_rebuild_seed_test.sql)도 별도의 빈 임시 DB에서 실행합니다. 레거시 스케줄러 매퍼는 아직 범위나 표준 감사 컬럼을 사용하지 않아 변경된 DDL과 호환되지 않습니다.
- 기존 스케줄러·발령 서비스에는 아직 연결하지 않았습니다. 실행 이력·lease 저장 계층, 명시 구성용 실행기·heartbeat와 범위 대상 열거·등록 키는 아래와 같이 준비했으나 운영 lifecycle 및 실제 업무 호출부를 전환해야 합니다. 직원 → 겸직 잠금, 각 업무 트랜잭션의 정책·lease 커밋 직전 재검증 연결, 검증된 작업자·IP와 인증·권한 전환도 선행되어야 합니다. 신규 정책 DDL이나 판정 결과만으로 다기관 실행을 활성화하지 않습니다.

#### 사업장별 실행 이력과 lease 저장 계층

- [실행 이력](../../table/sys_scheduler_execution.sql)은 기관·사업장과 작업 정의를 복합 FK로 참조합니다. 기관·사업장 → 작업 정의 → 실행 이력 순으로 생성합니다. 기존 `sys_scheduler_history`와 seed는 보존합니다. 기존 이력에는 생성 작업자가 없으므로 `instance_id`나 이관 작업자를 원본 생성자로 추측하여 복사하지 않습니다. 과거 이력의 소유 범위·감사 주체를 확인하는 별도 이관은 아직 남아 있습니다.
- [범위 실행 매퍼](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerExecutionMapper.java)는 명시한 기관·사업장·작업별 lease 획득/갱신/반납, 실행 시작/완료와 이력 조회를 제공합니다. [실행 식별자](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerRun.java)의 `create`로 **매 획득 시도마다 새 UUID 토큰**을 만들고 해당 실행 전체에서 유지합니다. 토큰은 `lock_owner`, 실행 이력의 `run_token`에 저장하며 실제 프로세스의 `instance_id`와 구분합니다. 이전 실행의 식별자를 새로운 획득 시도에 재사용하지 않습니다.
- lease 시간은 해당 사업장 작업 정의의 `lock_timeout_seconds`를 사용합니다. 획득은 원자적 UPDATE로 직렬화하며 활성 기관·사업장·작업과 만료 여부를 검사합니다. 갱신·시작·완료는 같은 토큰과 **아직 만료되지 않은** lease를 요구합니다. DB 실제 시각 `clock_timestamp()`를 사용하므로 긴 트랜잭션의 시작 시각을 현재 시각처럼 사용하지 않습니다. 반납은 비활성화·만료 후에도 자기 토큰만 정리할 수 있고 교체된 소유자의 잠금을 지우지 못합니다. 이미 실행 이력을 만든 토큰의 재획득도 거부합니다.
- 시작은 작업의 `RUNNING` 상태와 실행 이력 INSERT를, 완료는 작업의 종료 상태와 이력 UPDATE를 각각 한 SQL 문장으로 처리합니다. 이력 기록 실패 시 작업 상태 변경도 롤백됩니다. 같은 사업장·작업·토큰의 `RUNNING` 이력만 완료할 수 있으며 종결된 이력을 다시 덮어쓰거나 다른 실행의 이력 ID를 사용할 수 없습니다. 실패 완료는 이전 성공 시각을 보존합니다. 최초 생성은 생성 감사값만 기록하고 실제 변경에는 수정 감사값을 남기며 배치 감사 IP는 NULL입니다.
- 매퍼의 변경 건수 0은 성공이 아닙니다. 범위 실행기는 획득 실패를 실행 거부로, 갱신·시작·완료의 0건을 lease/실행 상태 상실로 명시 처리하고 성공 보고를 중단합니다. 실제 업무 커밋을 막으려면 아래 컨텍스트의 트랜잭션 가드를 각 호출부에 연결해야 합니다. 조회와 변경의 DB 예외도 전파합니다. 토큰은 인증·권한이나 업무 변경의 fencing을 대신하지 않으며 정책 확인·직원 잠금·커밋 직전 lease 검증과 함께 묶어야 합니다.
- lease를 잃은 실행은 신규 소유자의 작업 상태나 자기 과거 이력을 일반 완료 경로로 덮어쓰지 못합니다. `setAbandoned`는 먼저 같은 기관·사업장·작업 정의 행을 `FOR UPDATE`로 잠그고 그 잠금 아래 최신 소유자·만료 시각을 판정합니다. 따라서 만료로 보인 lease를 heartbeat가 동시에 갱신하는 경우 갱신/실패 확정이 직렬화되며, 갱신이 먼저 커밋되면 해당 `RUNNING` 이력의 실패 확정은 0건으로 거부됩니다. 실패 확정은 이 행에 연결된 자신의 토큰·이력 ID의 미삭제 `RUNNING` 이력만 `FAILED`로 바꾸고 작업 정의나 신규 소유자의 이력은 변경하지 않습니다. 다른 범위/토큰·완료 이력도 거부합니다. 프로세스가 종료되어 실패 처리를 못 한 과거 이력과 작업 상태의 근거 기반 정비·운영 알림, 획득 전 생략 이력은 후속 범위입니다. 이 행 잠금은 업무 데이터 변경 전체의 fencing을 대체하지 않습니다.
- [실행 저장 계층 DB 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerExecutionDatabaseTest.java)는 아무 테이블도 없는 `TENANT_TEST_*` 격리 DB에서 실행합니다. [동시 획득 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerLeaseConcurrencyDatabaseTest.java)는 같은 **전용 클러스터**에 UUID 이름의 빈 DB를 직접 생성·삭제하므로 테스트 계정에 DB 생성 권한도 필요합니다. 공유·운영 클러스터에서는 실행하지 않습니다. 실행 명령은 `.\gradlew.bat test --tests "com.main.app.common.scheduler.ScopedSchedulerExecutionDatabaseTest" --tests "com.main.app.common.scheduler.ScopedSchedulerLeaseConcurrencyDatabaseTest"`이며 건너뛰기 없이 수행됐는지 확인합니다.

#### 명시 구성용 범위 실행기와 업무 커밋 가드

- [범위 실행기](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerExecutor.java)는 **Spring 자동 등록 대상이 아니며** 기존 실행기·등록기·관리 API·인사 서비스에 연결하지 않았습니다. 검증된 호출부에서 범위·작업자와 트랜잭션 관리자를 명시해야 합니다. 프로세스 안의 중복 가드와 DB lease 모두 기관·사업장·작업을 포함하며 다른 사업장의 동일 작업은 독립적으로 실행합니다. 결과도 기관·사업장 범위를 함께 반환합니다.
- 정책 → 작업 메타데이터·시간대 → 새 토큰의 lease 획득 → 정책 재검사 → 시작 이력 → heartbeat·업무 → 최종 lease·정책 재검사 → 성공 이력 순서입니다. 수동 실행은 사용 중지·일시중지를 무시하지만 업무 보류·누락/비활성 범위·누락 작업은 거부합니다. 시작·heartbeat 등록·업무·최종 검사·완료 이력의 오류는 성공으로 보고하지 않으며, 실패 이력까지 기록하지 못하면 로그와 결과 메시지에 미확정을 명시합니다. 반납 실패도 로그에 남기며 임의로 새 소유자의 lease를 지우지 않습니다.
- 제어 DB 호출은 10초 timeout을 설정한 `REQUIRES_NEW` 트랜잭션으로 처리합니다. 외부 업무 트랜잭션 안에서 실행기를 호출하면 거부합니다. 작업은 [범위 컨텍스트](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerJobContext.java)를 받아 **각 업무 트랜잭션 안에서** `guardCurrentTransaction()`을 호출해야 합니다. 이 메서드는 즉시 검사와 Spring `beforeCommit` 재검사를 등록합니다. 기존 인사 서비스·운영 등록기에는 이 가드를 연결하지 않았습니다.
- 업무 연결을 보유한 상태에서 별도 제어 연결이 필요하며 heartbeat도 별도 연결을 사용합니다. 운영 연결 풀의 여유 용량·고갈·timeout·종료 대기는 아직 검증하지 않았습니다. 검사는 이전 트랜잭션/캐시의 허용 결과를 재사용하지 않지만 **마지막 검사와 물리적 커밋 사이의 경합까지 막는 fencing이나 RLS가 아닙니다**. 이미 커밋한 업무를 나중의 실행 실패 처리로 롤백할 수 없으므로 부분 반영·재실행의 업무 계약도 필요합니다.
- heartbeat는 최소 60초인 DB lease에 대해 20초 간격으로 갱신합니다. **기존 전역 실행기의 재시도 유예와 달리**, 갱신 0건이나 DB 오류 한 번에도 즉시 상실 상태를 고정하고 worker를 interrupt합니다. 업무가 interrupt를 무시해도 이후 가드·최종 검사는 실패하지만 임의의 업무 코드를 강제 중단하지는 못합니다. 진행 중 heartbeat와 종료를 동기화하여 완료 뒤 늦은 interrupt를 막고, 자기 heartbeat가 건 interrupt는 실패 이력 기록 전에 정리합니다.
- `close()`는 신규 실행기 호출을 거부하고 이미 시작한 작업의 heartbeat는 작업 종료까지 유지한 뒤 풀을 종료합니다. 아래 등록기는 별도 `close()`로 cron 등록을 취소하며 실행기 수명주기는 소유자가 함께 닫아야 합니다. 운영 lifecycle·운영 인사 작업 연결은 구현하지 않았습니다. 신규 경로를 기존 전역 스케줄러와 중복 실행하거나 이 준비 단계만으로 다기관 서비스를 활성화하지 않습니다.
- [실행기 DB 통합 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerExecutorDatabaseTest.java)는 전용 클러스터에 UUID 이름의 DB를 생성·삭제하며 실제 Spring/MyBatis 트랜잭션으로 성공·감사값·반납, 커밋 직전 lease/정책 변경 시 업무 롤백, 새 소유자의 상태 보존과 별도 스레드 heartbeat를 검사합니다. `.\gradlew.bat test --tests "com.main.app.common.scheduler.ScopedSchedulerExecutor*Test"`를 실행하고 `TENANT_TEST_*` 미설정으로 DB 검증이 건너뛰어지지 않았는지 확인합니다.

#### 명시 구성용 범위 스케줄 등록기와 대상 열거

- [범위 등록 매퍼](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerRegistrationMapper.java)는 활성 기관·사업장·작업 정의를 명시적 `(tenant_id, branch_id, job_code)`로 열거합니다. 비활성/삭제된 기관·사업장·정의는 결과에 포함하지 않고, **활성 정의의 비활성 작업은 포함**하여 기존 등록을 취소할 수 있게 합니다. 데이터베이스 오류, null 결과/행, 중복된 범위 키는 새 스냅샷을 적용하지 않고 기존 등록을 유지합니다.
- [범위 등록기](../../../src/main/java/com/main/app/common/scheduler/ScopedSchedulerRegistrar.java)는 Spring 자동 등록 대상이 아니며 기존 전역 `SchedulerManager`와 완전히 분리했습니다. 실행 허용 job 구현 map의 코드를 확인한 뒤 `(TenantScope, jobCode)` 키별 cron/시간대 등록을 관리하므로 같은 job이 여러 사업장에 있어도 서로 덮어쓰거나 한 사업장의 변경이 다른 등록을 취소하지 않습니다. DB가 제공한 범위·cron·zone·시작/보정 설정을 사용하고, callback은 범위와 시스템 작업자를 함께 넘겨 범위 실행기에만 전달합니다. DB 값을 임의 Java 클래스나 메서드로 해석하지 않습니다.
- 각 정의의 `zone_id`를 사용해 cron을 검증합니다. 잘못된 cron/zone이나 등록 실패는 해당 범위의 stale 등록을 취소하고 로그를 남기며, 다른 범위의 등록은 유지합니다. 첫 성공 새로고침에서 활성 등록만 시작/보정 실행을 예약하며 시작 실행이 보정 실행보다 우선합니다. 이후 실행과 manual 시작 시에도 실행기가 현재 정책·업무 보류·lease를 다시 검사합니다.
- 등록기에는 periodic refresh나 Spring lifecycle wiring이 없습니다. 호출부가 허가된 scheduler service의 mapper·실행기·job allowlist·신뢰된 시스템 감사 주체·TaskScheduler를 명시 구성하고 새로고침 주기 및 종료 순서도 관리해야 합니다. `close()`는 cron 등록만 취소하며 공유 실행기를 자동 종료하지 않습니다. 현재 등록기의 actor 문자열, 전역 scope 열거 권한, 연결 풀·운영 스케줄 동시성은 아직 운영 인증/권한 검증을 거치지 않았으므로 운영에 연결하거나 다기관 활성화에 사용할 수 없습니다.
- [범위 등록기 단위 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerRegistrarTest.java)와 [대상 열거 DB 테스트](../../../src/test/java/com/main/app/common/scheduler/ScopedSchedulerRegistrationDatabaseTest.java)는 같은 job의 다중 기관·사업장 등록 키, 설정 변경·비활성 취소, DB 조회 실패 시 기존 등록 보존, per-scope 시작/보정 실행과 활성 정의 SQL 조건을 확인합니다. 등록기 단위 테스트는 `.\gradlew.bat test --tests "com.main.app.common.scheduler.ScopedSchedulerRegistrarTest"`로, DB 테스트는 전용 클러스터에서 `.\gradlew.bat test --tests "com.main.app.common.scheduler.ScopedSchedulerRegistrationDatabaseTest"`로 실행합니다.

### 인사 발령 전환

- [기존 발령 서비스](../../../src/main/java/com/main/app/erp/humen/personnelmove/PersonnelMoveService.java)·[업무 XML](../../../src/main/resources/mapper/erp/humen/personnelmove/PersonnelMoveMapper.xml)은 `hrm_person_assignment`와 `hrm_person_concurrent`를 사용합니다. API URL, `scope=main|concurrent`, 사번·부서코드 응답과 버전 수정 계약은 유지합니다. 사번은 `employee_no_snapshot`, 부서는 `department_key`로 저장하고, 발령일에 유효한 확정 조직의 부서키를 서버에서 결정합니다.
- [기존 자동 적용 서비스](../../../src/main/java/com/main/app/erp/humen/personnelmove/AssignmentApplyService.java)는 같은 신규 발령을 본직·겸직에 적용합니다. 기존 스케줄러가 활성 `com_corp`의 기관·사업장·직원을 열거하여 명시적으로 전달합니다. 미래 발령 제외, 날짜·처리순서 우선, 적용 키/버전 재실행 방지, 업무 보류 및 lease 상실 시 롤백 계약을 유지합니다. **스케줄 정책·등록기 전체를 재설계본으로 전환한 것은 아닙니다.**
- 인사 상세·내 정보·공식 구성원의 경력/학력 조회는 `hrm_person_career`·`hrm_person_education`를 사용합니다. 경력의 `organization_name`은 기존 응답의 `companyName`으로 유지하며, 학력·경력은 사번이 아닌 같은 범위의 `person_key`로 연결합니다. 선교·국외선교 조회도 신규 발령 및 `sys_country`를 읽습니다.
- HTTP 업무는 기존 `TenantDomainService`와 `TenantScope`를 재사용하며 요청에서 결정한 도메인 범위를 기존 Mapper에 전달합니다. 조회·수정과 코드·부서·인사 JOIN에 같은 기관·사업장 조건을 적용합니다. 별도 `Scoped…` 업무 경로를 추가하지 않습니다. 인사 소스 전환에서는 DDL/FK를 변경하지 않았으며, 이후 `com_corp` 직접 외래키만 제거했습니다. 조직개편 관리는 기존 `hrm_org_reorg`를 유지합니다.

#### 인사 업무 배포 전 준비

1. 기존 업무 쓰기와 자동 발령 반영을 중지하고 원본 및 복구용 백업을 확보합니다. 빈 재설계 테이블을 둔 채 소스만 먼저 배포하면 기존 이력이 보이지 않으므로 함께 전환해야 합니다.
2. 확인된 `com_corp` 범위, 직원·공통코드·`sys_country`와 기존 조직개편/부서를 먼저 준비합니다. 기관·사업장이나 작업자를 기본값으로 추측하지 않습니다. 필요한 파견 국가코드가 새 발령에서 유효한지도 대조합니다.
3. 기존 발령키와 직원키, 겸직키·번호 및 사번, 본직·겸직의 `applied_assignment_key`/버전을 일치하게 보존합니다. 기존 `dept_cd`는 **발령일 당시 같은 범위의 확정 조직 부서키**에 대응시켜야 합니다. 부서가 없거나 대응이 모호하면 임의 부서를 선택하지 않고 원본을 확인합니다.
4. 학력·경력의 직원 연결, `company_name`→`organization_name`, 삭제·활성 값과 원본 감사값을 검증하여 적재합니다. 기존 감사 주체를 이관 작업자로 덮어쓰지 않습니다. 이번 소스 작업에 운영 데이터 이관 스크립트나 이관 이력 테이블을 추가하지 않았습니다.
5. 범위별 행 수·내용·적용 포인터, 인사 상세·발령·내 정보·공식 조회, 재실행 무변경과 복구를 확인한 뒤 쓰기/자동 반영을 재개합니다. 구 테이블·seed는 이관 및 복구 확인 전까지 삭제하지 않습니다. 계정·권한과 스케줄 정책 전체의 다기관 전환 완료로 해석하지 않습니다.

#### 발령 적용 상태의 후행 참조와 적용 SQL

- 발령 적용 상태 후행 제약 (`../../tenant_hrm_assignment_references.sql` ??? ?? ???? ??)은 준비 DB에서 겸직과 발령을 적재한 뒤 실행합니다. 겸직 포인터가 같은 기관·사업장·직원·겸직에 속한 발령을 가리키는지 검사하고, 적용 버전이 원본보다 큰 경우를 거부합니다. 적용 상태 참조 테스트 (`../../../src/test/java/com/main/app/erp/humen/personnelmove/AssignmentStateReferenceDatabaseTest.java` ??? ?? ???? ??)는 격리 DB에서 롤백, 범위·대상·버전, 지연 검증을 확인합니다.
- `hrm_person`의 본직 포인터는 이번 소스 전환 후 `hrm_person_assignment`의 키·버전을 기록합니다. 기존 포인터와 키를 보존하는 데이터 이관이 선행되어야 합니다. 본직 포인터 FK를 새로 추가하지 않았으며 후행 제약 정책 확대도 보류합니다.

#### 이번 전환 단계의 검증 경계

- 이번 인사 업무 소스 전환은 루프백 임의 포트의 별도 PostgreSQL 16.1 클러스터에서 검증했습니다. 실제 신규 DDL을 사용하는 인사 업무 DB 9건을 포함해 관련 Java 58건, 선교 SQL의 실제 PostgreSQL 실행과 프론트 API 계약 10건이 **실패·오류·건너뛰기 0건**으로 통과했습니다. 백엔드 본문·테스트 컴파일도 통과했습니다. 전용 클러스터를 종료하고 임시 데이터·자격증명을 정리했습니다.
- Java 검증 대상은 `com.main.app.erp.humen.personnelmove.*Test`, `com.main.app.erp.humen.manager.ManagerServiceTest`, `com.main.app.erp.humen.myprofile.*Test`, `com.main.app.official.MissionDomainFlowTest`, `com.main.app.common.tenant.TenantDomainServiceTest`입니다. 루트에서 `.\gradlew.bat test`에 해당 `--tests` 선택자를 함께 전달합니다. 프론트 폴더에서는 위 격리 DB의 `MISSION_SQL_TEST_PSQL`/`PG*`를 지정한 뒤 `node --test tests\mission-country-sql.test.mjs tests\official-mission-api.test.mjs`를 실행합니다. 전체 Spring Boot 컨텍스트·실제 운영 계정·인증/권한 전체 E2E·운영 데이터 이관은 이번 검증 범위가 아닙니다.
- 아래 검증 기록은 별도 이관 경로를 폐기하기 전의 과거 결과입니다. 현재 실행 가능한 스크립트를 뜻하지 않습니다.

- 2026-11-16 검증은 공유 DB와 분리한 PostgreSQL 16.1 임시 클러스터, 루프백 임의 포트와 임시 암호를 사용했습니다. 기존 개발 설정의 접속 정보나 데이터를 사용하지 않았으며, 검증 후 전용 클러스터를 종료하고 테스트 데이터와 임시 자격증명을 제거했습니다.
- 공통코드·발령 seed의 감사값·출처·버전 보존, 명시적 부서 대응, 잘못된 범위·선행 이관·시간대·IP·등록자와 중복 이관의 거부, 이력 INSERT 실패 시 대상 행까지 롤백되는 동작을 확인했습니다. 테스트를 위한 DDL 준비 등을 포함해 SQL 검사는 102회 수행했으며, 이 중 예상 실패 18건을 확인했습니다.
- 신규 코드·발령·겸직 매퍼와 기존 발령 규칙·적용·컨트롤러·스케줄러 테스트 16건, 기존 도메인·요청 범위·권한·연혁·기관 소개 매퍼 테스트 16건은 건너뛰기 없이 통과했습니다. 신규 관련 테이블만 준비한 DB에서 구조 검증도 통과했습니다. 이는 기존 테이블을 포함한 전체 전환이나 실제 HTTP 인증·권한 격리의 완료를 뜻하지 않습니다.
- 후속 인사 코드 참조 보강에서 직원·겸직·학력·경력의 복합 FK 15개와 공통 출처 검증을 추가했습니다. 직원·겸직·학력·경력·발령·조직 이관 fixture 6개가 감사값 보존 검사를 통과했고, 누락 코드·다른 출처·삭제된 이력·이력 INSERT 충돌 등 seed 실패 35건을 예상대로 거부했습니다. 기존 행을 대상으로 한 추가형 마이그레이션과 신규 관련 테이블 구조 검증도 통과했습니다. 인사 코드 참조와 기존 코드·발령·겸직·적용·컨트롤러·스케줄러의 Java 회귀 테스트 19건은 실패·건너뛰기 없이 통과했습니다.
- 후속 발령 적용 상태 보강에서 복합 FK·본직/겸직·버전 제약, 역방향 지연 검사와 사업장별 적용 SQL을 검증했습니다. 격리 PostgreSQL에서 원본 적용 포인터를 포함하는 발령 seed와 후행 제약 설치, 후행 제약 누락·트리거 비활성화 시 구조 검사 거부를 확인했습니다. 별도 두 연결에서 적용 포인터 변경 선행/발령 버전 변경 선행을 각각 실행해 잠금 대기와 시간 초과 롤백, 커밋 이후 잘못된 버전 변경의 거부를 확인했습니다. 관련 Java 회귀 21건은 실패·건너뛰기 없이 통과했습니다.
- 2026-11-17 스케줄 정책 보강은 별도 PostgreSQL 16.1 클러스터와 루프백 임의 포트·임시 암호로 검증했습니다. 실제 `psql` 이관 fixture에서 정책·감사값 보존과 같은/다른 사업장 재이관 거부, 신규 관련 테이블의 구조 검사를 통과했습니다. 사업장 간 정책 격리, NULL 작업의 사업장 전체 중지, 자동/수동 차이·우선순위, 시간 경계, 비활성·삭제·누락 범위 차단과 이관 실패·이력 실패 시 롤백을 확인했습니다. 신규 정책과 기존 정책·발령 적용·스케줄러 Java 회귀 23건은 실패·건너뛰기 없이 통과했습니다.
- 2026-11-18 실행 이력·lease 저장 계층은 별도 PostgreSQL 16.1 클러스터에서 검증했습니다. 신규 이력의 구조 검사, 교차 기관·사업장 조회/변경과 FK 거부, 시작/완료 이력 실패 시 작업 상태 롤백, 만료 lease의 갱신/기록 거부, 교체된 소유자의 이전 토큰 거부와 완료 재기록 방지를 확인했습니다. 실제 두 JDBC 연결의 동시 획득은 같은 사업장에서 정확히 1건, 다른 사업장에서는 독립적으로 성공했습니다. 관련 정책·실행기·발령 회귀 50건은 실패·건너뛰기 없이 통과했습니다. 전용 클러스터를 종료하고 임시 데이터·자격증명을 제거했습니다.
- 후속 범위 실행기·heartbeat 보강은 새 전용 PostgreSQL 16.1 클러스터에서 검증했습니다. 실제 Spring/MyBatis 트랜잭션의 성공·감사값·반납, 커밋 직전 다른 연결이 lease를 만료시키거나 정책을 중지했을 때 업무 롤백, 교체 소유자의 작업·이력 보존과 이전 실행의 실패 확정, 별도 스레드 heartbeat의 interrupt 정리, 동일 트랜잭션의 lease·메타데이터 재조회와 사업장 격리를 확인했습니다. 신규 단위 13건·실행기 DB 통합 6건과 기존 정책·실행 저장 계층·동시 획득·발령 회귀를 합친 **69건이 실패·오류·건너뛰기 0건**으로 통과했습니다. 테스트용 DB 잔여 0건과 전용 클러스터 정지를 확인하고 임시 데이터·암호·helper를 제거했습니다. 운영 스케줄러에는 연결하지 않았습니다.
- 후속 범위 발령 적용 서비스는 새 전용 PostgreSQL 16.1 클러스터에서 검증했습니다. 신규 실제 DB 통합 8건과 관련 인사 매퍼·후행 참조·스케줄 정책·실행기·동시 획득 회귀를 합친 **81건이 실패·오류·건너뛰기 0건**으로 통과했습니다. 서울 기준일, 본직·겸직의 원자 적용과 버전 재적용, 재실행 시 감사값 불변, 다른 기관·사업장 격리와 실제 행 잠금을 확인했습니다. 이후 인라인 검사가 끝난 뒤 `beforeCommit` 직전에 다른 제어 트랜잭션으로 lease 만료/업무 보류를 커밋하도록 테스트를 보강하고 신규 8건을 다시 실행해 전체 업무 롤백을 확인했습니다. 테스트용 DB 잔여 0건·전용 클러스터 정지와 임시 데이터·암호·helper 제거를 확인했으며 기존 테이블·운영 적용 경로는 변경하지 않았습니다.
- 후속 범위 스케줄 등록·대상 열거는 별도 PostgreSQL 16.1 전용 클러스터에서 검증했습니다. 같은 작업 코드의 기관·사업장별 cron 키 분리, 설정 변경·비활성·삭제·폐기된 scope 재조정, DB 조회 오류·null/중복 스냅샷 시 기존 등록 보존, 사업장별 시작/보정 실행과 업무별 zone, 실제 SQL의 활성 기관·사업장·정의 필터 및 비활성 작업 정의 보존을 확인했습니다. 신규 등록기 단위 9건·대상 열거 DB 2건과 기존 스케줄 실행기·정책·발령 적용 회귀를 합친 **105건이 실패·오류·건너뛰기 0건**으로 통과했습니다. 테스트 DB 잔여 0건·전용 클러스터 정지와 임시 데이터·암호·helper 제거를 확인했습니다. 등록기와 기존 전역 스케줄러에는 연결하지 않았습니다.
- 후속 `setAbandoned` lease 경합 보강에서 격리 PostgreSQL 두 연결로 실행한 heartbeat가 lease 갱신을 보유한 동안 실패 확정이 실제 행 잠금에서 대기하고, 갱신 커밋 후에는 `RUNNING` 이력을 변경하지 않음을 확인했습니다. 이 신규 동시성 케이스와 관련 스케줄·인사·등록 회귀를 합친 **106건이 실패·오류·건너뛰기 0건**으로 통과했습니다. 전용 DB 잔여 0건, 클러스터 종료와 임시 자격증명 정리도 확인했습니다.
- 다음 순서는 현재 부서의 조직개편별 내부키 대응, 범위 등록기 운영 lifecycle·시스템 권한·상실 lease 과거 이력 정비, 준비된 실행기·적용 서비스의 운영 호출부 및 발령 CRUD 전환 → 계정·세션·권한·메뉴의 일괄 전환 → 파일·정적 URL·검색/RAG·캐시·내보내기·배치 격리 → 실제 런타임 계정과 연결 풀을 사용한 허용/거부 통합 검증입니다. RLS 및 실제 운영 계정 검증은 하지 않았습니다.
- 위 과거 검증 당시에는 기존 발령 DB 테스트가 개발 설정과 폐기된 migration에 의존했습니다. 이번 인사 소스 전환에서는 [기존 DB 테스트](../../../src/test/java/com/main/app/erp/humen/personnelmove/PersonnelMoveDatabaseTest.java)를 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`로 지정한 폐기 가능한 DB와 실제 신규 DDL로 변경했습니다. 개발 접속 설정을 읽지 않으며 환경변수가 없으면 명시적으로 skip됩니다. 모든 접근 경로의 격리를 검증하기 전 기존 테이블을 삭제하거나 다기관 서비스를 활성화하지 않습니다.

## 목표 운영 기준

다음 항목은 기관·사업장 분리의 목표 설계 원칙입니다. 현재 적용 범위나 배포 상태는 앞의 전환 기록 및 실제 구현과 구분합니다.

### 기관·사업장 등록과 도메인

- [com_corp](../../table/com_corp.sql)의 한 행이 기관·사업장 범위 하나이며, `(tenant_id, branch_id)`가 식별자이자 도메인 매핑의 기준입니다. 기관·사업장·도메인을 위한 별도 정의 테이블은 만들지 않습니다.
- 요청된 도메인 매핑은 `(1, 1) → www.church.co.kr`, `(1, 2) → www.churchbyosan.co.kr`, `(2, 1) → www.build.co.kr`, `(3, 1) → www.test.co.kr`입니다. 도메인은 대소문자를 구분하지 않으며 소문자로 저장합니다. 실제 등록 시에는 도메인 외에 `com_corp`의 필수 기관 정보와 감사 주체도 확인해야 합니다.
- 도메인 호스트를 `tenant_id`, `branch_id`로 해석한 뒤 모든 조회·수정에 해당 범위 조건을 적용합니다. 미등록 도메인은 거부하며, 도메인은 범위를 찾는 값이지 사용자 권한 증명이 아닙니다.
- 도메인은 전역 유일한 소문자 ASCII 호스트명으로 저장하며 포트·경로·와일드카드는 허용하지 않습니다. 신뢰 프록시와 TLS 설정은 운영 환경에서 별도로 검증합니다.
- 기존 개발 DB의 애플리케이션 접속 계정은 RLS 우회 권한이 있으므로, 이 계정에 정책을 추가하는 것만으로는 격리가 보장되지 않습니다. RLS를 적용한다면 운영 애플리케이션에 우회 권한이 없는 별도 계정을 사용하고 테이블 소유자 우회도 방지해야 합니다.

### 사용자와 권한 범위

| 구분 | 접근·권한 부여 범위 |
|---|---|
| 시스템 관리자 | 모든 기관·사업장에 접근하고 권한을 관리할 수 있음 |
| 대표 사업장의 기관 전산담당자 | 본인 기관의 대표 사업장과 하위 사업장에 대해 권한 관리 |
| 사업장 전산담당자 | 본인 사업장에 대해서만 권한 관리 |
| 일반 사용자 | 명시적으로 부여받은 기관·사업장과 기능에만 접근 |

- 위 범위는 역할에 부여된 권한의 최대 범위이며, 실제 조회·수정과 권한 부여는 인증된 사용자의 역할 및 허용 범위를 검증합니다. 대표 사업장에 속한다는 사실만으로 기관 전체 관리 권한을 부여하지 않습니다.
- 기관 전산담당자도 다른 기관의 권한은 관리하지 않습니다. 사업장 전산담당자는 다른 사업장의 권한을 관리하지 않습니다. 부여 가능한 역할·권한 목록을 제한하여 권한 상승을 막고 부여·회수 이력을 기록합니다.
- 사번과 로그인 계정은 기관·사업장별로 별도 관리합니다. 다른 사업장을 직접 관리해야 하는 전산담당자는 해당 사업장의 계정으로 로그인할 수 있습니다. 같은 ID 문자열을 공유 계정이나 권한으로 간주하지 않습니다.
- 시스템 관리자 권한은 일반 기관 권한과 명확히 구분하고 사용 이력을 남깁니다. 특정 ID 문자열만으로 시스템 관리자 권한을 부여하지 않습니다. 시스템 관리자의 인증 방식과 권한 변경 절차는 상세 설계합니다.
- 도메인과 사용자 권한이 일치하지 않으면 접근을 거부합니다. 대표기관의 다중 사업장 조회는 해당 기관과 사업장에 명시적으로 허용된 범위에서만 수행합니다.

### PK·FK와 유일성

- 모든 테이블의 PK에 `tenant_id`, `branch_id`를 포함하고 필요한 업무 키를 뒤에 둡니다. 업무 키가 여러 컬럼이면 모두 함께 둡니다. 기관·사업장 정의 테이블에서 두 범위 컬럼만으로 행을 식별할 수 있다면 같은 컬럼을 중복하지 않고 PK를 구성하며, 기관의 전역 유일성 등 추가 제약은 별도로 설계합니다.
- FK는 특정 업무 행 간의 직접적인 관계를 DB 차원에서 보장해야 할 때만 사용합니다. 같은 기관·사업장에 속하는 관계라면 FK에 두 범위 컬럼을 포함합니다. 부모·자식 계층 값과 공통 코드·국가 같은 기준정보 값에는 이 정책에 따라 FK를 두지 않습니다.
- FK를 두지 않는다고 논리적 관계나 범위 규칙이 사라지는 것은 아닙니다. 계층·기준정보 값은 애플리케이션과 이관 전후 검증으로 관리하며, DB FK가 이를 보장한다고 문서화하거나 후행 제약으로 다시 추가하지 않습니다. CHECK·UNIQUE 등 다른 제약은 별도 업무 규칙으로 유지·검토합니다.
- 사번과 로그인 ID는 각각 기관·사업장 내에서 유일합니다. 다른 업무번호의 유일 범위와 소프트 삭제된 행을 유일성에 포함할지는 업무별로 정의합니다.
- 복합키는 FK·인덱스와 조인 조건이 길어지므로 실제 데이터량과 쿼리를 기준으로 인덱스 및 성능을 검증합니다. 기관·사업장 조건을 빠뜨린 조회가 안전하다고 가정하지 않습니다.

### 기관·사업장별 데이터

#### 저장소의 단일 기관 기준 seed

- 신규 빈 DB 재생성은 저장소 루트에서 `psql -X -d <대상DB> -f docs\table\create_all.sql`을 실행하고, 이어서 `psql -X -d <대상DB> -f docs\table_seed\load_all.sql`을 실행합니다. SQL 파일은 UTF-8로 처리하므로 한글을 입력할 때도 터미널을 UTF-8로 설정합니다. 접속 호스트·포트·사용자는 환경에 맞게 지정하고, 각 실행에서 연결된 DB 이름을 다시 입력합니다. 비대화형 실행 시 `-v confirm_database=<대상DB>`를 사용할 수 있습니다.
- 테이블 스크립트는 로그인 없는 `church_owner`, 비관리자 로그인 `church_app`, 소유자 지정 및 권한 부여 권한, `public` 스키마 생성 권한이 필요합니다. `pg_trgm`과 `pgcrypto` 확장도 설치하므로 확장 생성 권한이 필요합니다. DDL과 확장 생성은 하나의 트랜잭션이며 오류 시 롤백됩니다.
- seed 스크립트는 저장소의 **단일 기관 기준 데이터 전체**를 적재하고 마지막에 시퀀스를 조정합니다. 백업이나 운영 데이터 복구가 아닙니다. 대상 테이블 전체가 비어 있어야 하며 기존 데이터에 추가하거나 재실행하지 않습니다. 실행 전 대상 DB·백업·seed의 내용과 도메인, 관리자 계정, 역할·약관을 확인하고 모든 사업장의 쓰기·ID 발급과 캐시된 ID를 가진 세션을 중지합니다. 예시 도메인과 기존 관리자 비밀번호 해시를 실제 환경에 그대로 사용하지 않습니다.
- 실행 시 기관의 실제 호스트, 원본 시간대의 UTC 오프셋 분, 스케줄러 이력의 실제 등록자, 동의 ID `10`, `11`, `12`별 실제 등록자를 JSON 객체로 입력합니다. 실제 근거가 없는 값은 추정하지 않습니다. 비대화형 실행은 `church_domain`, `source_utc_offset_minutes`, `source_created_by`, `source_creators` 변수를 `psql -v`로 전달할 수 있습니다. 오프셋은 원본 시각에 적용 가능한 값인지 직접 확인합니다.
- 일부 개별 seed와 시퀀스 조정은 자체 트랜잭션을 사용하므로 **seed 일괄 실행 전체는 원자적이지 않습니다**. 오류가 나면 이후 실행을 중단하지만 앞서 적재된 데이터는 남을 수 있습니다. 원인을 확인하고 백업에서 복원하거나 별도의 빈 DB를 다시 준비한 후 처음부터 실행합니다. 데이터가 들어 있는 DB에 무작정 재실행하지 않습니다.
- [일괄 생성 테스트](../../../src/test/resources/sql/bootstrap_create_test.sql)는 `church_owner`와 `church_app` 역할이 준비된 별도의 빈 `bootstrap_test_*` DB에서만 실행합니다. 테스트용 입력으로 전체 DDL·seed와 시퀀스를 검사하므로 실제 DB에서는 실행하지 않습니다.

- seed는 직접 INSERT만 수행하며 대상 범위의 빈 상태, 기관 활성 여부, 원본 감사값과 시간대의 적합성을 사전 검사하지 않습니다. PK·UNIQUE·FK·CHECK 등 DDL 제약은 적용되지만, 다른 키의 기존 행이 있는 범위까지 재실행을 막지는 않습니다. 실행 전 대상과 원본, 필요한 선행 데이터 및 입력값을 확인합니다. 운영 데이터의 재적재에는 사용하지 않습니다.

- 명시적인 ID를 적재해도 PostgreSQL 시퀀스는 자동으로 전진하지 않습니다. 모든 seed 적재 후, 모든 사업장의 쓰기·ID 발급을 중지하고 캐시된 ID를 가진 기존 세션도 종료한 상태에서 시퀀스 조정 SQL (`../../seed_sequence_sync.sql` ??? ?? ???? ??)을 실행합니다. 전체 행의 최대 ID와 시퀀스 예약 상한을 비교하며 이미 앞선 시퀀스는 되돌리지 않습니다. 스크립트의 대상은 현재 고정 ID를 사용하는 10개 시퀀스이며, 다른 데이터나 게시물·댓글·첨부파일에 고정 ID를 별도로 적재하면 해당 시퀀스는 별도로 확인해야 합니다. `ALTER SEQUENCE RESTART`는 트랜잭션으로 롤백되지만 `setval`은 롤백되지 않습니다.

  ```powershell
  psql -X -v ON_ERROR_STOP=1 -f docs\seed_sequence_sync.sql
  ```

  실행 대상 DB와 백업을 먼저 확인합니다. 증가폭 1, `NO CYCLE`이 아닌 시퀀스 또는 최대치 초과는 오류로 중단합니다. [시퀀스 테스트](../../../src/test/resources/sql/seed_sequence_sync_test.sql)는 빈 전용 DB에서 경계값과 재실행을 확인합니다.

- 스케줄러 실행 이력·약관·동의 seed의 대상 범위와 일부 원본 감사 주체는 확인된 근거가 필요하므로 `psql` 변수로 남겨 두었습니다. 계정·약관·동의의 기존 시간대 없는 시각에 사용할 UTC 오프셋도 직접 지정해야 합니다. SQL은 이 입력값의 출처와 시간대 적합성을 검증하지 않습니다.

- 현재 저장소의 기존 기준 seed는 한 기관·한 사업장의 데이터로 확인된 범위에 한해 최초 등록한 `(tenant_id, branch_id) = (1, 1)`에 적재한다. 두 값은 **기준 seed SQL에만 명시**하고, 적재 전 해당 기관과 사업장이 등록·활성화되어 있어야 한다. 다른 사업장을 선택하는 실행 인자로 사용하지 않는다.
- 새 기준 행의 표준 삭제·감사값은 `false`, `NULL`, `NULL`, `'system'`, `CURRENT_TIMESTAMP`, `inet '0.0.0.0'`, `'system'`, `CURRENT_TIMESTAMP`, `inet '0.0.0.0'` 순으로 명시한다. `0.0.0.0`은 기준 seed용 자리표시자이지 요청의 실제 IP가 아니다. `CURRENT_TIMESTAMP`는 PostgreSQL의 트랜잭션 시각이다. 이 규칙을 DDL 기본값이나 애플리케이션의 쓰기 규칙으로 옮기지 않는다.
- 기준 seed의 기존 `reg_*`·`upd_*` 등 보존용 컬럼은 덮어쓰지 않는다. 삭제된 원본, 실제 사용자·약관 동의 및 실행 이력 등 기존 상태와 감사 근거를 보존해야 하는 경로는 기준 초기화와 분리한다. 기존 삭제를 `false`로 리셋하거나 확인되지 않은 삭제 정보를 만들어 넣지 않는다. 이관 이력의 작업자는 실제 실행자가 제공한다.
- 애플리케이션과 일반 이관 경로는 `(1, 1)`을 기본값으로 사용하지 않는다. 애플리케이션은 인증된 사용자의 검증된 기관·사업장과 감사 주체를 쓰고, 일반 이관은 확인된 원본·대상 범위를 명시한다.
- 게시물·댓글 seed 제거 전 29개 seed는 격리 PostgreSQL에서 테스트용 범위·시간대·작업자로 적재해 행 내용을 대조했다. 이 검증은 현재 변경된 seed 전체에 대한 재검증이나 운영 복원 검증을 대신하지 않는다.
- 인사 기준 seed는 `com_code` → `hrm_org_reorg` → `hrm_org_dept` → `hrm_person` → `hrm_person_concurrent` → `hrm_person_assignment` → `sys_user` 순서로 적재한다. 부서 이력 및 기존 발령·겸직 샘플 seed는 제거했다.
- 일부 역할·프로그램 레거시 DDL의 표준 감사 컬럼은 `reg_*`/`upd_*`에서 계산되는 생성 컬럼이다. 기준 seed에서만 해당 입력값을 표준 초기값으로 명시하고 일반 이관과 애플리케이션의 쓰기 방식은 유지한다. 게시물·파일·약관·동의·스케줄러 이력의 추가 기준화에서는 원본 삭제 상태 및 감사 이력을 덮어쓰지 않도록 초기 데이터와 이력을 구분해야 한다.

- 국가코드를 포함한 데이터는 기관·사업장별로 별도 관리합니다. 한 사업장의 수정·삭제는 다른 사업장의 데이터에 반영하지 않습니다.
- 사업장 최초 생성 시 기준 데이터를 해당 범위로 복사할 수 있습니다. 최초 복사의 출처·버전·작업자를 기록하되, 이후 자동 동기화하거나 다른 사업장 데이터를 덮어쓰지 않습니다.
- 참조 관계와 유일성은 해당 데이터의 기관·사업장 범위를 반영합니다. 공통 데이터의 생성·수정 주체와 변경 이력을 해당 범위에서 확인할 수 있어야 합니다.

### 수정·삭제와 변경 이력

- 일반 변경은 UPDATE를 사용하고, 업무상 삭제는 프로젝트의 소프트 삭제 정책을 따릅니다. 단순 수정을 위해 DELETE 후 INSERT를 사용하지 않습니다.
- 등록·수정·삭제 시 실제 작업자를 기록합니다. 공통 감사 컬럼은 최초 등록과 마지막 수정만 보여 주므로, 변경 전후 이력이 필요한 업무는 별도의 감사 이력을 설계합니다.
- 물리 삭제는 법적 삭제, 보존 기간 만료 또는 승인된 운영 정리 등 별도 절차가 필요한 경우에만 수행합니다. 참조 무결성, 백업·이력·파일·검색 인덱스 등 파생 데이터에 미치는 영향을 확인합니다.
- 정리 대상 판단은 마지막 수정일시가 아니라 `deleted_at`을 기준으로 합니다. 정리 주기와 보존 기간은 업무별로 정하며, 30일은 검토용 예시일 뿐 전체 테이블에 적용되는 확정 기간이 아닙니다.
- 기존 첨부와 게시물에는 삭제자 컬럼 없이 삭제된 행이 있습니다. 이관 시 삭제자를 추측해 채우지 않으며, 과거 이력의 결측과 신규 삭제의 필수 기록을 구분해 검증합니다.
- 보존 기간, 삭제 후 복구 및 업무별 이력 대상은 개인정보 보호와 실제 운영 요구를 검토해 별도로 확정합니다. 불필요한 개인정보와 비밀값을 이력에 복제하지 않습니다.

### 백업과 복구

- 소프트 삭제 보존과 DB 백업은 별도입니다. 현재 DB에서 물리 삭제한 데이터도 이전 백업에는 남을 수 있으므로 백업 보관·폐기와 개인정보 정책을 함께 정합니다.
- 전체 DB 백업과 필요 시 WAL 기반 특정 시점 복구를 설계하고, 복구 테스트와 백업 실패 알림을 운영합니다. 보관 기간과 허용 가능한 데이터 손실 시간은 운영 요구에 따라 확정합니다.
- 특정 기관·사업장만 복구할 때는 백업을 격리된 환경에 먼저 복원하고 대상 범위의 데이터·참조 관계를 검증한 후 반영합니다. 다른 기관 데이터를 덮어쓰지 않으며 파일과 검색 데이터도 별도로 검증합니다.

### 변경 데이터와 RAG

- RAG에 제공하는 대상 데이터의 등록·수정·소프트 삭제 및 승인된 물리 삭제를 변경 이벤트로 기록합니다. 원본 변경과 이벤트 기록은 같은 DB 트랜잭션에서 성공하거나 함께 취소되어야 합니다. 관리자 스크립트·배치 등 애플리케이션 외 변경 경로도 누락되지 않도록 설계합니다.
- 이벤트에는 기관·사업장 범위, 대상 식별자, 변경 종류와 처리에 필요한 최소 정보만 기록합니다. 삭제 시에도 원본이 없어져 갱신 대상이 사라지지 않도록 삭제 대상 식별 정보를 유지합니다.
- 백그라운드 처리기는 이벤트별 처리 상태와 재시도를 관리하고, 검색 문서·임베딩을 갱신하거나 삭제합니다. 재처리해도 결과가 일관되도록 멱등성을 보장하고, 장애 후 재처리와 반복 실패의 알림·운영 절차를 마련합니다.
- 동일 대상의 이벤트가 중복되거나 순서가 바뀌어 처리되어도 오래된 내용이 최신 내용을 덮어쓰지 않도록 버전 검사, 대상별 순서 보장 또는 현재 원본 재조회와 삭제 처리를 설계합니다. 이벤트 처리 상태 변경 자체가 무한히 새 이벤트를 만들지 않도록 대상과 처리 경계를 정합니다.
- `updated_at`이나 가장 큰 이벤트 시퀀스 값만을 처리 완료 기준으로 삼지 않습니다. 같은 시각의 변경, 삭제, 트랜잭션 커밋 순서 차이 및 실패한 이벤트를 놓치지 않아야 합니다.
- 최초 색인과 변경분 처리 사이의 누락·중복을 방지하고, 주기적인 정합성 점검 및 재구축 방법을 마련합니다. 권한과 기관·사업장 범위는 검색 및 결과 제공에도 적용합니다.
- RAG 문서·인덱스 갱신은 모델 재학습과 다릅니다. 업무 데이터 변경마다 LLM 전체를 재학습하지 않습니다. 제공 대상과 개인정보·민감정보의 사용 범위는 별도로 승인합니다.

### 격리 검증

테스트 환경에 기관 A의 사업장 1·2와 기관 B의 사업장 1을 구성하고, 각 사업장에 동일한 업무 키나 코드값을 포함해 다음을 검증합니다.

1. 다른 기관·사업장의 ID를 직접 지정하거나 요청 내용을 조작해도 조회·등록·수정·삭제가 허용되지 않습니다.
2. 시스템 관리자, 기관 전산담당자, 사업장 전산담당자와 일반 사용자의 허용·거부 범위 및 권한 부여·회수를 확인합니다. 미등록 도메인과 도메인·사용자 권한 불일치도 거부합니다.
3. 국가코드 등 기준정보 값이 다른 사업장으로 전파되지 않는지 확인합니다. 직접 업무 행 관계는 복합 FK로 범위를 보호하고, FK를 두지 않는 기준정보·계층 값은 애플리케이션 및 이관 전후 검증이 올바른 범위를 유지하는지 확인합니다.
4. 파일 다운로드, 캐시, 내보내기, 배치·스케줄, 검색·RAG 결과에도 동일한 범위가 적용됩니다.
5. 변경 이벤트의 실패·재시도·중복·순서 역전과 삭제 후 검색 결과 제거를 검증합니다.
6. RLS를 적용한다면 실제 애플리케이션 DB 계정과 연결 풀에서 정책 우회 및 컨텍스트 누출 여부를 검증합니다.

격리 기준과 테스트를 통과하기 전에는 단일 DB 사용만으로 안전한 다기관 운영이 가능하다고 판단하지 않습니다.

전체 테이블 전환 후 스키마 구조 검증 (`../../validate_tenant_schema.sql` ??? ?? ???? ??)을 `psql`로 실행합니다. `public` 스키마의 애플리케이션 테이블에 이름 형식, 필수 컬럼·타입·배치·복합 PK가 맞지 않거나 범위 컬럼에 기본값·자동 생성이 있거나 선언된 같은 스키마의 FK가 기관·사업장 범위를 포함하지 않거나 아직 검증되지 않았으면 읽기 전용 트랜잭션에서 실패합니다. `com_corp` 외래키는 요구하지 않습니다. 이 검사는 구조만 확인하며 인증, 실제 데이터 접근이나 파일 격리를 대신하지 않습니다. 현재 기존 테이블은 아직 기준에 맞지 않으므로 검증이 실패하는 것이 정상입니다.

현재 `/data/**` 정적 이미지 경로는 파일의 기관·사업장 소유 범위를 검사하지 않습니다. DB 조회 정책만 추가해서는 이 경로의 교차 사업장 접근을 차단할 수 없으므로, 실제 다기관 운영 전에 파일 저장 경로와 제공 경로를 함께 전환하고 직접 URL 접근도 검증해야 합니다.
