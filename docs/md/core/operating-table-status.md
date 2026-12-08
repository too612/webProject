# 운영 테이블 기준 DDL 현황

> **후속 변경 — 2026-12-09:** 권한 런타임과 빈 DB 생성 경로는 [프로그램 액션 기반 단일 체계](auth-permissions.md)로 변경했다. 아래 구 권한 테이블 공존 표와 개수는 2026-11-20 조사 기록으로 보존하며, 현재 유지·삭제 판단에는 위 문서를 사용한다.

> **상태 스냅샷 — 2026-11-20.** 사용자가 제공한 운영 테이블 **34개**를 기준 목록으로 삼고, 당시 [`docs/table`](../../table)의 실제 `CREATE TABLE` 이름과 대조했다. 아래 집계는 당시 조사 기록이다. 이후 계정·약관의 기존 DDL 3개는 테스트 fixture로 옮겼고 `board` DDL은 재생성 대상에서 제외했다. 조사 당시 운영 DB에 접속하지 않았으므로 이 표는 실제 배포 여부를 직접 확인한 결과가 아니다. 현재 DDL이나 배포 상태를 판단하기 전에 관련 파일과 후속 변경을 다시 확인한다.

| 구분 | 수 | 의미 |
|---|---:|---|
| 유지 | 31 | 운영 목록의 이름으로 DDL이 있으며, 별도 명명 전환 대상 3개에는 해당하지 않는다. 일부는 재설계본과 공존한다. |
| 명명 변경 후보 | 3 | 운영 이름과 신규 이름의 DDL이 모두 있다. 이름 변경이 완료된 것은 아니다. |
| 운영 목록 외 추가 | 16 | 운영 목록에 없는 별도 DDL이다. 연혁 2개는 런타임 채택, 나머지는 개별 전환·제거 판단 대상이다. |

조사 당시 운영 이름 기준으로는 **34개 모두 DDL에 남아 있고 누락은 0개**였다. 당시 저장소의 **53개**는 운영 이름 34개에 명명 변경 후보의 신규 이름 3개와 운영 목록 외 추가 16개를 더한 수다. `com_post_ai_chunk`와 `com_post_revision`은 제공받은 운영 목록에 있으므로 신규로 세지 않는다.

## 1. 유지 — 운영 이름 31개

여기서 **유지**는 이름이 유지됐다는 뜻이며 컬럼·키·호출부가 같거나 전환이 끝났다는 뜻이 아니다. 오른쪽에 표시한 재설계본도 각 원본 DDL과 공존하며, 아래 추가 목록에 한 번만 집계한다.

| 운영 테이블명 | 저장소 상태 / 별도 재설계본 |
|---|---|
| `board` | 조사 당시 동일 이름 DDL 존재. 현재 재생성 대상에서 제외. |
| `cal_event` | 동일 이름 |
| `com_chat_knowledge` | 동일 이름 |
| `com_code` | 동일 이름 |
| `com_comment` | 동일 이름 |
| `com_corp` | 동일 이름 |
| `com_file` | 동일 이름 |
| `com_history` | 이관 원본으로 보존. 런타임 서비스는 `org_history_year`로 전환 |
| `com_history_event` | 이관 원본으로 보존. 런타임 서비스는 `org_history_event`로 전환 |
| `com_post` | 동일 이름 |
| `com_post_ai_chunk` | 동일 이름 |
| `com_post_revision` | 동일 이름 |
| `hrm_assignment` | 동일 이름 + `hrm_person_assignment` |
| `hrm_career` | 동일 이름 + `hrm_person_career` |
| `hrm_concurrent_person` | 동일 이름 + `hrm_person_concurrent` |
| `hrm_education` | 동일 이름 + `hrm_person_education` |
| `hrm_org_dept` | 동일 이름 |
| `hrm_org_dept_hist` | 동일 이름. 부서 변경 이력은 이 테이블을 기준으로 유지. |
| `hrm_org_reorg` | 동일 이름 + `hrm_reorganization` |
| `hrm_person` | 동일 이름 |
| `hrm_worship_time` | 동일 이름 |
| `sys_country_code` | 동일 이름 + `sys_country` |
| `sys_menu` | 동일 이름 |
| `sys_program` | 동일 이름 + `sys_program_definition` |
| `sys_role` | 동일 이름 + `sys_role_definition` |
| `sys_role_program_permission` | 동일 이름 + `sys_program_role_permission` |
| `sys_scheduler_business_hold` | 동일 이름 + `sys_scheduler_hold` |
| `sys_scheduler_history` | 동일 이름. `sys_scheduler_execution`은 별도 실행 관리용이며 이름 변경으로 보지 않음. |
| `sys_scheduler_job` | 동일 이름 + `sys_scheduler_definition` |
| `sys_scheduler_pause` | 동일 이름 + `sys_scheduler_suspension` |
| `sys_user_role` | 동일 이름 + `sys_user_role_assignment` |

## 2. 명명 변경 후보 — 3개

[테이블 명명 표준](./table-naming-standard.md)에 명시된 전환 대상이다. 원본과 신규 테이블의 컬럼·키 계약이 달라 단순한 `RENAME`으로 끝난 상태가 아니다. 원본 DDL은 재생성 경로에서 제외하고 이관 테스트용으로 보존했다.

| 현재 운영 이름 | 신규 이름 | 저장소 상태 |
|---|---|---|
| `users` | [`sys_user`](../../table/sys_user.sql) | 신규 DDL·seed 사용, 실제 DB 원본 삭제는 별도 |
| `terms_policy` | [`sys_terms_policy`](../../table/sys_terms_policy.sql) | 신규 DDL·seed 사용, 실제 DB 원본 삭제는 별도 |
| `user_terms_consent` | [`sys_user_terms_consent`](../../table/sys_user_terms_consent.sql) | 신규 DDL·seed 사용, 실제 DB 원본 삭제는 별도 |

## 3. 운영 목록 외 추가 — 16개

운영 목록에 없는 업무 재설계 및 실행 관리 테이블이다. 별도 이관·seed 이력 DDL은 남아 있지 않다. **운영 목록에 없다는 사실은 삭제 가능하거나 도입이 승인됐다는 뜻이 아니다.**

이 중 `org_history_year`·`org_history_event`는 연혁 API·챗봇에, 인사 재설계 4개(`hrm_person_assignment`, `hrm_person_concurrent`, `hrm_person_career`, `hrm_person_education`)는 기존 인사 업무 소스에 연결했다. 발령의 국가 검증과 선교 조회는 `sys_country`를 참조한다. 실제 배포·운영 데이터 이관 완료를 뜻하지 않으며, 나머지를 일괄 채택하거나 삭제하지 않았다.

| 구분 | 수 | 별도 테이블 |
|---|---:|---|
| 공통코드·인사·조직 재설계 | 5 | `hrm_person_assignment`, `hrm_person_career`, `hrm_person_concurrent`, `hrm_person_education`, `hrm_reorganization` |
| 기관 소개·연혁·국가코드·권한 재설계 | 7 | `org_history_year`, `org_history_event`, `sys_country`, `sys_program_definition`, `sys_role_definition`, `sys_program_role_permission`, `sys_user_role_assignment` |
| 스케줄러 정책 재설계 | 3 | `sys_scheduler_definition`, `sys_scheduler_hold`, `sys_scheduler_suspension` |
| 스케줄러 실행 관리 | 1 | `sys_scheduler_execution` |

인사 전환은 기존 발령·겸직 CRUD/자동 반영과 인사 상세·내 정보·공식 구성원·선교 조회가 대상이다. `hrm_reorganization`을 사용하는 조직개편 업무 전환과 scope 구조/FK 정책 재검토는 보류했다. 기존 인사 테이블과 기준 seed는 이관 원본으로 보존한다. [배포 전 준비](./tenant-data-policy.md#인사-업무-배포-전-준비)를 확인한다.

### 남은 전환의 직접 의존성

- **조직개편:** `hrm_org_dept`와 `hrm_org_dept_hist`의 조직개편 FK가 기존 `hrm_org_reorg`를 참조한다. 새 헤더만 쓰면 부서·이력 저장이 실패할 수 있으므로 기존 데이터·키와 두 참조를 함께 처리해야 한다. 인사 발령의 부서 결정, 조직관리 및 부서 조회 호출부도 함께 전환해야 한다.
- **권한 4개:** 로그인은 `sys_user`를 사용하지만 권한 조회는 범위를 제한한 기존 역할·프로그램 테이블을 사용한다. 신규 `sys_user_role_assignment`는 `sys_user`의 내부 계정 번호를 참조하므로 계정과 역할의 동일성·이관을 확인하지 않고 연결하면 사용자 권한이 달라질 수 있다.
- **스케줄러 4개:** 신규 정의·정책·실행 저장 계층은 준비되어 있으나 기존 운영 등록기·관리 API·업무 실행에 연결되지 않았다. 작업 등록, 수동 실행, lease와 업무 보류를 함께 전환해야 중복 실행이나 누락을 피할 수 있다.
- **국가:** 현재 런타임에서 새 `sys_country`를 직접 사용하는 곳은 발령 국가 검증과 두 선교 조회다. 현재 소스에는 기존 `sys_country_code`를 조회하는 국가 관리·선택 API가 확인되지 않는다. [신규 국가 seed](../../table_seed/sys_country_seed.sql)는 기존 기준 데이터 200건을 새 테이블에 적재하며 실제 운영 데이터 이관은 별도다.

## 이력 테이블 삭제 검토

- **제거:** 운영 부서 변경 이력의 중복 DDL과 별도 재설계 이관 이력 DDL을 모두 제거했다. 이관 이력에 의존하던 별도 이관 스크립트도 폐기했다. 운영 테이블과 기준 seed는 유지했다.
- **이관 원본 보존:** `com_history`·`com_history_event`는 런타임 전환 후에도 실제 데이터 이관·백업 복원·레거시 감사 보존 확인 전까지 유지한다. [연혁 전환 및 제거 판단](./tenant-data-policy.md#배포-전-이관과-기존-테이블-제거-판단)을 따른다. 별도 이관 이력 테이블은 새로 만들지 않았다.
- **유지:** `hrm_org_dept_hist`(부서 변경), `com_post_revision`(게시물 버전), `sys_scheduler_history`(운영 실행 이력)는 업무 데이터다. 채택한 연혁 `org_history_year`·`org_history_event`와 실행 제어용 `sys_scheduler_execution`도 로그 전용이 아니다.
- **제거:** `sys_menu_seed_history`, `sys_seed_application`은 제거했다. 기준 seed는 대상 테이블을 잠그고 해당 범위에 행이 하나라도 있으면 중단한다. 모든 행을 물리 삭제한 뒤에는 이전 적용 여부를 판별하지 못하므로 운영 재적재용으로 사용하지 않는다.

## 관리 기준

- 운영 목록이 바뀌거나 저장소에 DDL이 추가되면, 운영 이름의 존재 여부와 신규 이름의 공존 여부를 각각 다시 대조한다.
- 명명 변경은 기존 이름의 직접 호출부·FK·seed·이관 경로를 대체하고 검증한 뒤에만 완료로 표기한다. 기존 이름과 재설계본이 공존하는 동안은 한 쪽을 임의로 제거하지 않는다.
- 추가 테이블의 채택·통합·제외를 결정할 때는 연관 매퍼, FK, seed 및 이관·감사 이력의 의존성을 함께 확인한다. 이 표는 운영 적용이나 DROP의 근거로 사용하지 않는다.
- 범위·삭제·감사 기준과 도메인별 전환은 [기관·사업장 데이터 운영 기준](./tenant-data-policy.md), 물리 컬럼·제약·인덱스는 [DDL 조사표](./tenant-ddl-inventory.md)를 참조한다.
