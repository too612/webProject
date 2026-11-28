# 기관·사업장 DDL 전수 조사

## 2026-11-20 DDL 조사 기록

> 이 조사 이후 `com_corp`를 `(tenant_id, branch_id)` 기본키와 도메인 매핑 기준으로 변경하고 기관·사업장 보조 테이블 및 기관 프로필 이관 테이블을 제거했다. 현재 테이블 DDL의 `com_corp` 직접 외래키도 제거했고 `board`는 재생성 대상에서 제외했다. 2026-11-21에는 기준정보 값 참조 및 자기참조 계층 FK도 이관 운영 정책에 따라 제거했다. 아래 카탈로그 수치와 상세 행은 변경 전 스냅샷이므로 현재 DDL 검증 결과로 사용하지 않는다. 최신 카탈로그 조사가 필요하다.

이 문서의 표에는 조사 당시 존재했으나 현재 저장소에서 제거된 DDL 이름도 포함됩니다. 현재 파일이 없는 항목은 역사적 이름으로만 보존하며, 현재 스키마의 링크나 생성 절차로 해석하지 않습니다.

- 별도 루프백 PostgreSQL 16.1의 빈 전용 DB에서 필수 확장·함수와 테스트용 `DEV` 역할을 준비한 다음 `docs/table`의 DDL 78개를 파일별 트랜잭션으로 의존성에 따라 재시도해 모두 생성했다. 이후 `tenant_hrm_assignment_references.sql`도 적용했다. 기존 데이터나 운영·공유 개발 DB는 사용하지 않았다. PostgreSQL 카탈로그에서 78개 테이블의 표준 컬럼, PK·UNIQUE·FK와 인덱스 정의를 추출했다.
- 기존 후보 10개에 공통 컬럼 11개를 추가했다. 전체 78개에서 범위·삭제·감사 컬럼의 누락이나 타입·널 허용·배치 위반은 나오지 않았다. 카탈로그에서 테이블 78개, 컬럼 1,817개 모두 한글 본문이 있는 코멘트를 확인했다. 일부 역할·프로그램 계열의 표준 감사 컬럼은 여전히 원본 `reg_*`/`upd_*`에서 계산되는 생성 컬럼이다.
- 전체 구조 검사에는 `board`, `terms_policy`, `user_terms_consent`, `users`의 명명 위반 4건이 남았다. 계정·약관·동의 이력의 원본 사업장 FK는 대상 범위와 의미가 다르므로, 기존 접근 이력과 같이 정확한 테이블·제약명·원본 컬럼·참조 대상이 모두 일치하는 경우만 허용한다.
- `sys_tenant`는 `tenant_id` 전역 UNIQUE와 대표 사업장 복합 FK를, `sys_branch`는 기관 단일 FK를 사용하며 두 FK가 최초 등록 시 지연 검증된다. `sys_branch_domain.domain_name`은 전역 UNIQUE다. 원본 사업장을 가리키는 `sys_access_import_history`의 별도 FK는 대상 범위 FK와 의미가 다르며 구조 검증기는 정확한 원본 컬럼과 참조 대상에 대해서만 이를 예외로 처리한다. 이관 이력의 사용자·역할·원본 사업장 FK는 각각 같은 선두 컬럼의 비부분 인덱스가 없어 실제 쿼리와 쓰기 비용을 고려해 검토해야 한다.
- 재조사 중 구조 검증기의 범위 컬럼 기본값 미검출과 원본 사업장 FK 오검출을 수정했다. 전용 DB에서 구조 검증 Java 테스트 1건(실패·오류·skip 0), 기관 등록·게시판 구조·국가 이관 SQL 테스트 각 1회가 통과했다. 기준 seed 전체 및 기존 호출부 전체의 실행·격리 테스트는 수행하지 않았다.
- 기관·사업장 → 공통코드·국가·계정/권한 → 직원 → 겸직·조직 → 발령 → 발령 상태 후행 제약 순서는 관련 DDL과 이관 스크립트의 의존관계를 확인한 것이며, 모든 기준 seed가 이 순서로 실행 가능하다는 검증은 아니다. 원본 인사·조직·코드 이관은 아직 범위 없는 원본을 조회하는 경로가 있고, 조직개편별 부서 내부키는 실자료 확인이 필요하다.
- 최신 배치는 활성 `(1, 1)` 기관·사업장 등록 → `com_code` → `sys_country_code` → `hrm_person` → `hrm_org_reorg` → `hrm_org_dept` → `hrm_org_dept_hist` → `hrm_concurrent_person` → `hrm_career` → `hrm_education` → `hrm_assignment` 순서로 실행했다. 기준 seed 10개 모두 데이터와 고정 초기값을 확인했고 중복 실행 10건도 모두 거부됐다.
- 전환한 원본 테이블을 사용하는 MyBatis XML은 15개 파일에서 확인했다. 인증·권한 및 파일·검색 등 다른 접근 경로도 미완료이므로 다기관 운영과 기존 전역 스케줄러 연결을 활성화하지 않는다. 재생성 DDL과 일부 기준 seed 검증은 운영 준비 완료를 의미하지 않는다.

아래 표와 상세 정의는 앞선 조사 결과를 보존한 것으로, 2026-11-20 재조사의 전체 PK·FK·인덱스 상세 목록으로 갱신된 것은 아니다.

2026-11-19 현재 작업 트리의 DDL을 빈 전용 PostgreSQL 16 검증 DB에 적용한 카탈로그 기준이다. 운영 DB의 실제 상태나 데이터의 소유 범위는 확인한 것이 아니다.
2026-11-19 당시 `docs/table`에 있던 SQL을 각각 원자적으로 적용하고 선행 테이블이 없으면 재시도했다. 마지막에 발령 적용 상태 후행 제약을 추가했다. 대체용 공통코드 FK 마이그레이션은 당시 DDL에 이미 포함되어 중복 적용하지 않았다.

**이전 조사 후 변경:** `users`, `terms_policy`, `user_terms_consent`와 접근 이력의 DDL이 변경됐다. 아래 표는 계정·약관 행을 직접 확인해 부분 갱신한 이전 표이며 최신 전수 설치 결과는 위에 별도 기록했다. `board`는 범위 컬럼을 추가했지만 명명 기준을 충족하지 않는다. 전체 seed 실행 절차와 모든 기존 호출부의 격리는 미완료이므로 운영에 적용하지 않는다. 상세한 실행 조건은 [운영 기준](./tenant-data-policy.md)을 따른다.

이전 조사에서 범위 컬럼 미전환 후보였던 `com_code`, `hrm_assignment`, `hrm_career`, `hrm_concurrent_person`, `hrm_education`, `hrm_org_dept`, `hrm_org_dept_hist`, `hrm_org_reorg`, `hrm_person`, `sys_country_code`의 최신 상태는 위 검증 결과와 아래 표에 반영했다.

누락은 물리 컬럼명 기준이다. 별도 기존 이름의 감사값은 무시하거나 대체할 근거가 아니며, 원본 값과 의미를 이관 시 조사해야 한다. 타입/NULL 및 순서 이상도 별도 표시한다.
PK는 선두에 두 범위 컬럼이 있는지, 선언된 FK는 참조하는 쪽과 참조 대상의 선두 범위 컬럼 및 사업장 FK를 확인했다. 선언되지 않은 논리 관계는 FK 0건으로 표시되므로 무결성이 보장된다는 뜻이 아니다. 선두 인덱스 미확인 FK는 같은 컬럼 순서의 유효한 비부분 btree 인덱스가 없는 경우다. 부분·다른 순서 인덱스의 효용이나 추가 인덱스의 필요성은 실제 쿼리와 쓰기 비용을 보고 판단한다.
이 결과는 원본 데이터·감사값·권한·격리·배포 가능성을 보증하지 않는다. 모든 기존 테이블과 호출 경로는 보존한다.

## 이전 테이블별 카탈로그 스냅샷 (78개, 현재 상태 아님)

빈 전용 PostgreSQL에 최신 DDL 78개와 후행 발령 제약을 적용한 결과다. 범위·삭제·감사 컬럼의 이름, 타입/NULL 및 배치와 PK/FK·인덱스를 검사하며 데이터나 애플리케이션 격리를 보증하지 않는다. FK 선두 인덱스는 유효한 비부분 btree의 동일 컬럼 순서만 인정한다. `sys_branch`의 기관 FK는 정의 테이블 예외다.

| 테이블 | 누락: 범위 | 누락: 삭제 | 누락: 감사 | 존재 컬럼 타입/NULL·배치 | PK / FK / 인덱스 검토 |
|---|---|---|---|---|---|
| `board` (과거 조사) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| [`cal_event`](../../table/cal_event.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| [`com_chat_knowledge`](../../table/com_chat_knowledge.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| [`com_code`](../../table/com_code.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| `com_code_definition` (`../../table/com_code_definition.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `com_code_import_history` (`../../table/com_code_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`com_comment`](../../table/com_comment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 7개 |
| [`com_corp`](../../table/com_corp.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| [`com_file`](../../table/com_file.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 7개 |
| [`com_history`](../../table/com_history.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`com_history_event`](../../table/com_history_event.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`com_post`](../../table/com_post.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 15개 |
| [`com_post_ai_chunk`](../../table/com_post_ai_chunk.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`com_post_revision`](../../table/com_post_revision.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`hrm_assignment`](../../table/hrm_assignment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 8; 인덱스 11개 |
| [`hrm_career`](../../table/hrm_career.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 1; 인덱스 6개 |
| [`hrm_concurrent_person`](../../table/hrm_concurrent_person.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| `hrm_department` (`../../table/hrm_department.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| `hrm_department_history` (`../../table/hrm_department_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`hrm_education`](../../table/hrm_education.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 2; 인덱스 6개 |
| `hrm_employee` (`../../table/hrm_employee.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 5개 |
| `hrm_employee_import_history` (`../../table/hrm_employee_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_org_dept`](../../table/hrm_org_dept.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 9개 |
| [`hrm_org_dept_hist`](../../table/hrm_org_dept_hist.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 3; 인덱스 4개 |
| [`hrm_org_reorg`](../../table/hrm_org_reorg.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`hrm_person`](../../table/hrm_person.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 11개 |
| [`hrm_person_assignment`](../../table/hrm_person_assignment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 7개 |
| `hrm_person_assignment_import_history` (`../../table/hrm_person_assignment_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_career`](../../table/hrm_person_career.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| `hrm_person_career_import_history` (`../../table/hrm_person_career_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_concurrent`](../../table/hrm_person_concurrent.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 5개 |
| `hrm_person_concurrent_import_history` (`../../table/hrm_person_concurrent_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_education`](../../table/hrm_person_education.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 4; 인덱스 4개 |
| `hrm_person_education_import_history` (`../../table/hrm_person_education_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_reorganization`](../../table/hrm_reorganization.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `hrm_reorganization_import_history` (`../../table/hrm_reorganization_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_worship_time`](../../table/hrm_worship_time.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`org_history_event`](../../table/org_history_event.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `org_history_import_history` (`../../table/org_history_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`org_history_year`](../../table/org_history_year.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `org_profile` (`../../table/org_profile.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `org_profile_import_history` (`../../table/org_profile_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| `sys_access_import_history` (`../../table/sys_access_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 대상·원본 사업장 FK 있음; 선두 인덱스 미확인 FK 3; 인덱스 1개 |
| `sys_branch` (`../../table/sys_branch.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 정의 테이블 예외; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| `sys_branch_domain` (`../../table/sys_branch_domain.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_country`](../../table/sys_country.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_country_code`](../../table/sys_country_code.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| `sys_country_import_history` (`../../table/sys_country_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_menu`](../../table/sys_menu.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `sys_menu_seed_history` (`../../table/sys_menu_seed_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_program`](../../table/sys_program.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`sys_program_definition`](../../table/sys_program_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_program_role_permission`](../../table/sys_program_role_permission.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_role`](../../table/sys_role.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_role_definition`](../../table/sys_role_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_role_program_permission`](../../table/sys_role_program_permission.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_business_hold`](../../table/sys_scheduler_business_hold.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`sys_scheduler_definition`](../../table/sys_scheduler_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_scheduler_execution`](../../table/sys_scheduler_execution.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`sys_scheduler_history`](../../table/sys_scheduler_history.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`sys_scheduler_hold`](../../table/sys_scheduler_hold.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `sys_scheduler_import_history` (`../../table/sys_scheduler_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_job`](../../table/sys_scheduler_job.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_scheduler_pause`](../../table/sys_scheduler_pause.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`sys_scheduler_suspension`](../../table/sys_scheduler_suspension.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| `sys_seed_application` (`../../table/sys_seed_application.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| `sys_tenant` (`../../table/sys_tenant.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_terms_policy`](../../table/sys_terms_policy.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `sys_terms_policy_import_history` (`../../table/sys_terms_policy_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 대상·원본 사업장 FK 있음; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| [`sys_user`](../../table/sys_user.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| `sys_user_import_history` (`../../table/sys_user_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 대상·원본 사업장 FK 있음; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| [`sys_user_role`](../../table/sys_user_role.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user_role_assignment`](../../table/sys_user_role_assignment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user_terms_consent`](../../table/sys_user_terms_consent.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `sys_user_terms_consent_import_history` (`../../table/sys_user_terms_consent_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 대상·원본 사업장 FK 있음; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| `terms_policy` | 없음 | 없음 | 없음 | 일치 | 복합 PK·사업장 FK; 범위별 약관 유형·버전 UNIQUE; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| `user_terms_consent` | 없음 | 없음 | 없음 | 일치 | 복합 PK·사업장 FK; 같은 범위 사용자·약관 FK; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| `users` | 없음 | 없음 | 없음 | 일치 | 복합 PK·사업장 FK; 범위별 로그인 ID·이메일 UNIQUE; 선두 인덱스 미확인 FK 0; 인덱스 6개 |

아래는 이전 조사 시점의 스냅샷이며 현재 상태가 아니다.

## 이전 테이블별 누락과 관계 요약 (스냅샷)

| 테이블 | 누락: 범위 | 누락: 삭제 | 누락: 감사 | 존재 컬럼 타입/NULL·배치 | PK / FK / 인덱스 검토 |
|---|---|---|---|---|---|
| `board` (과거 조사) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`cal_event`](../../table/cal_event.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`com_chat_knowledge`](../../table/com_chat_knowledge.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`com_code`](../../table/com_code.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| `com_code_definition` (`../../table/com_code_definition.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `com_code_import_history` (`../../table/com_code_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`com_comment`](../../table/com_comment.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 타입/NULL: `is_deleted`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 1; 인덱스 4개 |
| [`com_corp`](../../table/com_corp.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | 없음 | 타입/NULL: `created_by`, `updated_by`, `updated_at`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| [`com_file`](../../table/com_file.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 타입/NULL: `is_deleted`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| [`com_history`](../../table/com_history.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`com_history_event`](../../table/com_history_event.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`com_post`](../../table/com_post.sql) | `tenant_id`, `branch_id` | `deleted_by` | 없음 | 타입/NULL: `deleted_at`, `created_at`, `updated_by`, `updated_at`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 13개 |
| [`com_post_ai_chunk`](../../table/com_post_ai_chunk.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 타입/NULL: `created_at`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`com_post_revision`](../../table/com_post_revision.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_assignment`](../../table/hrm_assignment.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 8; 선두 인덱스 미확인 FK 4; 인덱스 11개 |
| [`hrm_career`](../../table/hrm_career.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| [`hrm_concurrent_person`](../../table/hrm_concurrent_person.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| `hrm_department` (`../../table/hrm_department.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |
| `hrm_department_history` (`../../table/hrm_department_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`hrm_education`](../../table/hrm_education.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 2; 선두 인덱스 미확인 FK 1; 인덱스 6개 |
| `hrm_employee` (`../../table/hrm_employee.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 5개 |
| `hrm_employee_import_history` (`../../table/hrm_employee_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_org_dept`](../../table/hrm_org_dept.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 9개 |
| [`hrm_org_dept_hist`](../../table/hrm_org_dept_hist.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 3; 선두 인덱스 미확인 FK 2; 인덱스 4개 |
| [`hrm_org_reorg`](../../table/hrm_org_reorg.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| [`hrm_person`](../../table/hrm_person.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 11개 |
| [`hrm_person_assignment`](../../table/hrm_person_assignment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 7개 |
| `hrm_person_assignment_import_history` (`../../table/hrm_person_assignment_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_career`](../../table/hrm_person_career.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| `hrm_person_career_import_history` (`../../table/hrm_person_career_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_concurrent`](../../table/hrm_person_concurrent.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 6; 인덱스 5개 |
| `hrm_person_concurrent_import_history` (`../../table/hrm_person_concurrent_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_person_education`](../../table/hrm_person_education.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 4; 인덱스 4개 |
| `hrm_person_education_import_history` (`../../table/hrm_person_education_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_reorganization`](../../table/hrm_reorganization.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `hrm_reorganization_import_history` (`../../table/hrm_reorganization_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`hrm_worship_time`](../../table/hrm_worship_time.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`org_history_event`](../../table/org_history_event.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `org_history_import_history` (`../../table/org_history_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`org_history_year`](../../table/org_history_year.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `org_profile` (`../../table/org_profile.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `org_profile_import_history` (`../../table/org_profile_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| `sys_access_import_history` (`../../table/sys_access_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 대상·원본 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 2; 인덱스 1개 |
| `sys_branch` (`../../table/sys_branch.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 정의 테이블 예외; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| `sys_branch_domain` (`../../table/sys_branch_domain.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_country`](../../table/sys_country.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_country_code`](../../table/sys_country_code.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| `sys_country_import_history` (`../../table/sys_country_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_menu`](../../table/sys_menu.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_program`](../../table/sys_program.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| [`sys_program_definition`](../../table/sys_program_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_program_role_permission`](../../table/sys_program_role_permission.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_role`](../../table/sys_role.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_role_definition`](../../table/sys_role_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_role_program_permission`](../../table/sys_role_program_permission.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 2; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_business_hold`](../../table/sys_scheduler_business_hold.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_definition`](../../table/sys_scheduler_definition.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_scheduler_execution`](../../table/sys_scheduler_execution.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| [`sys_scheduler_history`](../../table/sys_scheduler_history.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_hold`](../../table/sys_scheduler_hold.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `sys_scheduler_import_history` (`../../table/sys_scheduler_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_scheduler_job`](../../table/sys_scheduler_job.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 1개 |
| [`sys_scheduler_pause`](../../table/sys_scheduler_pause.sql) | `tenant_id`, `branch_id` | `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| [`sys_scheduler_suspension`](../../table/sys_scheduler_suspension.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 1; 인덱스 2개 |
| `sys_tenant` (`../../table/sys_tenant.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 정의 테이블 예외; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_terms_policy`](../../table/sys_terms_policy.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `sys_terms_policy_import_history` (`../../table/sys_terms_policy_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user`](../../table/sys_user.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 4개 |
| `sys_user_import_history` (`../../table/sys_user_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user_role`](../../table/sys_user_role.sql) | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user_role_assignment`](../../table/sys_user_role_assignment.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| [`sys_user_terms_consent`](../../table/sys_user_terms_consent.sql) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 3개 |
| `sys_user_terms_consent_import_history` (`../../table/sys_user_terms_consent_import_history.sql` ??? ?? ???? ??) | 없음 | 없음 | 없음 | 일치 | PK 범위 포함; 사업장 FK 있음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 2개 |
| `terms_policy` | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_ip`, `updated_ip` | 타입/NULL: `created_by`, `created_at`, `updated_by`, `updated_at`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| `user_terms_consent` | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 타입/NULL: `created_at`; 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 1; 선두 인덱스 미확인 FK 0; 인덱스 5개 |
| `users` | `tenant_id`, `branch_id` | `is_deleted`, `deleted_at`, `deleted_by` | `created_by`, `created_at`, `created_ip`, `updated_by`, `updated_at`, `updated_ip` | 배치 불일치 | PK 누락/범위 미포함; 사업장 FK 없음; 범위 미포함 FK 0; 선두 인덱스 미확인 FK 0; 인덱스 6개 |

## 집계 및 범위

- 현재 `docs/table` DDL 76개, PostgreSQL 공용 테이블 76개. 표준 컬럼이 하나 이상 없는 테이블 34개.
- 타입/NULL 또는 컬럼 배치 불일치 34개; 사업장 FK 미정의 34개(기관·사업장 정의 제외); 범위 미포함 FK 보유 17개; 선두 인덱스 미확인 FK 보유 13개.
- 범위 컬럼이 있는 DDL 42개를 텍스트로 추가 확인했을 때 `tenant_id`, `branch_id` 기본값은 없고 `is_deleted` 기본값은 모두 `false`로 명시되어 있다.
- 표준 컬럼 누락 테이블: `board`, `cal_event`, `com_chat_knowledge`, `com_code`, `com_comment`, `com_corp`, `com_file`, `com_history`, `com_history_event`, `com_post`, `com_post_ai_chunk`, `com_post_revision`, `hrm_assignment`, `hrm_career`, `hrm_concurrent_person`, `hrm_education`, `hrm_org_dept`, `hrm_org_dept_hist`, `hrm_org_reorg`, `hrm_person`, `hrm_worship_time`, `sys_country_code`, `sys_menu`, `sys_program`, `sys_role`, `sys_role_program_permission`, `sys_scheduler_business_hold`, `sys_scheduler_history`, `sys_scheduler_job`, `sys_scheduler_pause`, `sys_user_role`, `terms_policy`, `user_terms_consent`, `users`.
- `docs/table_seed` 임시 작업 테이블: `com_code_import_context` (docs/table_seed/com_code_definition_seed.sql); `hrm_employee_import_context` (docs/table_seed/hrm_employee_seed.sql); `tenant_code_import_reference` (docs/table_seed/hrm_employee_seed.sql); `hrm_assignment_import_context` (docs/table_seed/hrm_person_assignment_seed.sql); `tenant_code_import_reference` (docs/table_seed/hrm_person_assignment_seed.sql); `hrm_career_import_context` (docs/table_seed/hrm_person_career_seed.sql); `tenant_code_import_reference` (docs/table_seed/hrm_person_career_seed.sql); `hrm_concurrent_import_context` (docs/table_seed/hrm_person_concurrent_seed.sql); `tenant_code_import_reference` (docs/table_seed/hrm_person_concurrent_seed.sql); `hrm_education_import_context` (docs/table_seed/hrm_person_education_seed.sql); `tenant_code_import_reference` (docs/table_seed/hrm_person_education_seed.sql); `hrm_reorganization_import_context` (docs/table_seed/hrm_reorganization_seed.sql); `org_history_import_context` (docs/table_seed/org_history_year_seed.sql); `org_profile_import_context` (docs/table_seed/org_profile_seed.sql); `sys_access_import_context` (docs/table_seed/sys_access_catalog_seed.sql); `sys_country_import_context` (docs/table_seed/sys_country_seed.sql); `sys_scheduler_import_context` (docs/table_seed/sys_scheduler_policy_seed.sql); `sys_terms_import_context` (docs/table_seed/sys_terms_policy_seed.sql); `sys_role_assignment_context` (docs/table_seed/sys_user_role_assignment_seed.sql); `sys_user_import_context` (docs/table_seed/sys_user_seed.sql); `sys_consent_import_context` (docs/table_seed/sys_user_terms_consent_seed.sql). 이들은 트랜잭션용 임시 테이블이며 영구 업무 테이블의 전환 완료로 세지 않는다.
- `docs` 및 `src/main`, `scripts`의 CREATE TABLE 검색 기준이며 테스트 fixture는 별도로 운영 DDL에 포함하지 않는다. 위 집계는 DDL의 스냅샷이고 데이터나 삭제 표시된 Git 파일을 복원하지 않는다.

## 전환 순서와 중단 조건

1. 기관·대표 사업장·도메인을 먼저 준비한다. `sys_tenant`의 기관 ID 전역 UNIQUE와 도메인 전역 UNIQUE를 보존하고, 기관↔대표 사업장 지연 FK에 따라 하나의 트랜잭션으로 등록한다. 도메인은 권한 증명이 아니다.
2. 기존 테이블의 실제 데이터·삭제 상태·감사 출처·시간대·IP와 명시적 소유 범위를 먼저 확정한다. 추측할 수 없는 원본은 이관하지 않는다. 전용 이관 이력과 검증, 중단·롤백 절차 없이 원본/감사값을 갱신하지 않는다.
3. 공통코드·국가·계정·역할/프로그램 등을 선행하고, 인사는 공통코드·국가 → 직원 → 겸직·조직 → 발령 순서로 옮긴다. 직원·겸직의 발령 포인터는 발령 이관을 끝낸 후 후행 제약으로 검증한다. 부서코드에서 조직개편별 부서 내부키를 추측하지 않는다.
4. 기존 기능에서 사용하는 메뉴·게시·첨부·일정·검색/AI 등 미전환 테이블은 소유 범위와 관련 FK/인덱스·seed 및 모든 호출부를 조사해 별도 단계로 설계한다. 신규 테이블과 기존 테이블을 함께 보존하면서 인증·권한 및 데이터 경로를 일괄 전환한다.
5. 범위별 읽기/쓰기, ID 직접 지정, 파일·캐시·내보내기·스케줄·검색과 실제 런타임 계정의 격리를 검증하기 전 기존 테이블을 삭제하거나 다기관 운영 및 기존 스케줄러 연결을 활성화하지 않는다.

## 현재 삭제 표시 파일의 호출 관계

- 삭제로 표시된 `cal_schema.sql`, `sys_permission_tables.sql`, `sys_scheduler.sql`은 현재 분리된 테이블 정의들과 겹치는 과거 생성 파일이다. 원본을 임의 복구하지 않는다.
- 삭제 표시된 나머지 생성·이관 관련 파일은 `com_code_retirement.sql`, `hrm_assignment_migration.sql`, `hrm_department_migration.sql`, `hrm_person_profile_photo_migration.sql`, `sys_country_code_restore_fks.sql`, `users_hrm_person_link.sql`이다. 내용과 실행 순서를 별도로 검토하기 전 이름만으로 다른 파일이 대체한다고 판단하지 않는다.
- 삭제 표시된 seed 13개 중 `com_chat_knowledge`, `com_code`, `com_history`, `hrm_assignment`, `hrm_career`, `hrm_department`, `hrm_education`, `hrm_person`, `hrm_worship_time`, `sys_country_code`, `sys_menu`의 seed는 `docs/table_seed`에 같은 이름의 파일이 있다. `sys_permission_seed.sql`, `sys_scheduler_seed.sql`은 같은 이름의 파일이 없다. 이름 일치는 내용·호출 순서의 동등성을 보장하지 않는다.
- 특히 Git 기준 기존 `hrm_department.sql`은 `hrm_org_reorg` 등을 생성하는 파일이었으나 현재 같은 경로의 DDL은 신규 `hrm_department`를 생성한다. 기존 `hrm_department_seed.sql`은 샘플 조직 seed였고 현재 같은 이름의 `docs/table_seed` 파일은 `hrm_reorganization_seed.sql`의 트랜잭션·임시 이관 문맥에서 신규 부서로 복사하는 내부 스크립트다. 서로 직접 대체하거나 단독 실행할 수 없다.
- `SchedulerDatabaseTest`는 삭제된 `sys_scheduler.sql`을, `PersonnelMoveDatabaseTest`는 삭제된 `hrm_assignment_migration.sql`을 여전히 참조한다. 문서에도 삭제된 마이그레이션, 퇴직 코드, 국가 FK 복구 및 스케줄러 파일 링크가 남아 있다. 해당 기존 테스트가 정상 실행된 것으로 간주하지 않는다.
- 기존 조직 매퍼·seed는 `hrm_org_dept`를 사용하고 신규 `hrm_department`와 병존한다. 물리 파일명/테이블명 유사성만으로 대체하거나 기존 구조를 삭제하지 않는다.

## 이번 검증과 미완료 범위

- 루프백 전용 임시 PostgreSQL에 현재 테이블 DDL 76개와 발령 후행 제약을 적용했다. 기존·신규 테이블이 공존하는 전체 스키마에 구조 검증기를 실행한 결과 표준 미준수로 실패했으며 이는 예상된 결과다.
- 범위 스케줄·발령 및 기존 관련 단위 테스트 106건을 별도 빈 테스트 DB로 재실행하여 실패·오류·건너뛰기 0건을 확인했다. `compileJava`도 통과했다. 클러스터 종료와 임시 데이터·자격증명 정리를 확인했다.
- 이번 조사에서는 기존 DDL·seed·업무 소스를 변경하거나 데이터를 이관하지 않았다. 34개 테이블의 소유 범위, 데이터와 감사 출처 및 논리 관계의 확인이 선행되어야 안전한 DDL/seed/호출부 전환을 확정할 수 있다. 파일·메뉴·게시·검색과 인증·권한의 격리 및 조직개편별 부서 대응은 미완료이며 다기관 운영은 활성화하지 않았다.

## 이전 PK·UNIQUE·FK·인덱스 상세 스냅샷

다음은 PostgreSQL 카탈로그가 재구성한 정의이며 PK/UNIQUE의 자동 인덱스도 포함한다. 후행 발령 제약 포함.

### `board`

- PK/UNIQUE: `board_pkey` PRIMARY KEY (rqst_no)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX board_pkey ON public.board USING btree (rqst_no)`; `CREATE INDEX idx_board ON public.board USING btree (rqst_no DESC)`; `CREATE INDEX idx_board_board_type ON public.board USING btree (board_type)`; `CREATE INDEX idx_board_group_order ON public.board USING btree (group_no DESC, order_no)`

### `cal_event`

- PK/UNIQUE: `cal_event_pkey` PRIMARY KEY (event_key)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX cal_event_pkey ON public.cal_event USING btree (event_key)`; `CREATE INDEX ix_cal_event_category_cd ON public.cal_event USING btree (category_cd) WHERE (use_yn = 'Y'::bpchar)`; `CREATE INDEX ix_cal_event_reg_dtm ON public.cal_event USING btree (reg_dtm DESC)`; `CREATE INDEX ix_cal_event_time_range ON public.cal_event USING btree (start_dtm, end_dtm) WHERE (use_yn = 'Y'::bpchar)`

### `com_chat_knowledge`

- PK/UNIQUE: `com_chat_knowledge_pkey` PRIMARY KEY (knowledge_id); `uq_com_chat_knowledge_intent_code` UNIQUE (intent_code)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX com_chat_knowledge_pkey ON public.com_chat_knowledge USING btree (knowledge_id)`; `CREATE INDEX ix_com_chat_knowledge_keywords_trgm ON public.com_chat_knowledge USING gin (keywords gin_trgm_ops)`; `CREATE INDEX ix_com_chat_knowledge_use_yn ON public.com_chat_knowledge USING btree (use_yn, priority, sort_order)`; `CREATE UNIQUE INDEX uq_com_chat_knowledge_intent_code ON public.com_chat_knowledge USING btree (intent_code)`

### `com_code`

- PK/UNIQUE: `com_code_pkey` PRIMARY KEY (code); `uq_com_code_parent_name` UNIQUE (parent_code, code_name)
- FK: `fk_com_code_parent_code` FOREIGN KEY (parent_code) REFERENCES com_code(code) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE UNIQUE INDEX com_code_pkey ON public.com_code USING btree (code)`; `CREATE INDEX ix_com_code_category_code ON public.com_code USING btree (category_code, sort_order, code)`; `CREATE INDEX ix_com_code_code_name ON public.com_code USING btree (code_name)`; `CREATE INDEX ix_com_code_parent_code ON public.com_code USING btree (parent_code, sort_order, code)`; `CREATE INDEX ix_com_code_use_yn ON public.com_code USING btree (use_yn, sort_order, code)`; `CREATE UNIQUE INDEX uq_com_code_parent_name ON public.com_code USING btree (parent_code, code_name)`

### `com_code_definition`

- PK/UNIQUE: `pk_com_code_definition` PRIMARY KEY (tenant_id, branch_id, code); `uq_com_code_definition_parent_name` UNIQUE (tenant_id, branch_id, parent_code, code_name)
- FK: `fk_com_code_definition_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_com_code_definition_parent` FOREIGN KEY (tenant_id, branch_id, parent_code) REFERENCES com_code_definition(tenant_id, branch_id, code) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE INDEX idx_com_code_definition_parent ON public.com_code_definition USING btree (tenant_id, branch_id, parent_code, sort_order, code)`; `CREATE UNIQUE INDEX pk_com_code_definition ON public.com_code_definition USING btree (tenant_id, branch_id, code)`; `CREATE UNIQUE INDEX uq_com_code_definition_parent_name ON public.com_code_definition USING btree (tenant_id, branch_id, parent_code, code_name)`

### `com_code_import_history`

- PK/UNIQUE: `pk_com_code_import_history` PRIMARY KEY (tenant_id, branch_id, code)
- FK: `fk_com_code_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_com_code_import_history_code` FOREIGN KEY (tenant_id, branch_id, code) REFERENCES com_code_definition(tenant_id, branch_id, code)
- 인덱스: `CREATE UNIQUE INDEX pk_com_code_import_history ON public.com_code_import_history USING btree (tenant_id, branch_id, code)`

### `com_comment`

- PK/UNIQUE: `com_comment_pkey` PRIMARY KEY (comment_id)
- FK: `com_comment_parent_comment_id_fkey` FOREIGN KEY (parent_comment_id) REFERENCES com_comment(comment_id) [선두 인덱스 미확인]
- 인덱스: `CREATE UNIQUE INDEX com_comment_pkey ON public.com_comment USING btree (comment_id)`; `CREATE INDEX idx_com_comment_ins_dt ON public.com_comment USING btree (ins_dt DESC) WHERE (is_deleted = false)`; `CREATE INDEX idx_com_comment_parent ON public.com_comment USING btree (parent_comment_id) WHERE (is_deleted = false)`; `CREATE INDEX idx_com_comment_pgm_ref ON public.com_comment USING btree (pgm_id, ref_id) WHERE (is_deleted = false)`
- 타입/NULL 차이: `is_deleted`: `boolean`, NULL (기준: `boolean`, NOT NULL)

### `com_corp`

- PK/UNIQUE: `com_corp_business_registration_number_key` UNIQUE (business_registration_number); `com_corp_corp_number_key` UNIQUE (corp_number); `com_corp_pkey` PRIMARY KEY (corp_id)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX com_corp_business_registration_number_key ON public.com_corp USING btree (business_registration_number)`; `CREATE UNIQUE INDEX com_corp_corp_number_key ON public.com_corp USING btree (corp_number)`; `CREATE UNIQUE INDEX com_corp_pkey ON public.com_corp USING btree (corp_id)`; `CREATE INDEX idx_com_corp_active_not_deleted ON public.com_corp USING btree (is_active, is_deleted)`; `CREATE INDEX idx_com_corp_name ON public.com_corp USING btree (corp_name)`
- 타입/NULL 차이: `created_by`: `character varying(50)`, NOT NULL (기준: `character varying(100)`, NOT NULL); `updated_by`: `character varying(50)`, NULL (기준: `character varying(100)`, NULL); `updated_at`: `timestamp with time zone`, NOT NULL (기준: `timestamp with time zone`, NULL)

### `com_file`

- PK/UNIQUE: `com_file_pkey` PRIMARY KEY (file_id)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX com_file_pkey ON public.com_file USING btree (file_id)`; `CREATE INDEX idx_com_file_ins_dt ON public.com_file USING btree (ins_dt DESC) WHERE (is_deleted = false)`; `CREATE INDEX idx_com_file_pgm_ref ON public.com_file USING btree (pgm_id, ref_id) WHERE (is_deleted = false)`; `CREATE INDEX idx_com_file_pgm_ref_usage ON public.com_file USING btree (pgm_id, ref_id, file_usage)`; `CREATE INDEX idx_com_file_usage ON public.com_file USING btree (file_usage)`
- 타입/NULL 차이: `is_deleted`: `boolean`, NULL (기준: `boolean`, NOT NULL)

### `com_history`

- PK/UNIQUE: `com_history_pkey` PRIMARY KEY (history_id); `uq_com_history_year_no` UNIQUE (year_no)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX com_history_pkey ON public.com_history USING btree (history_id)`; `CREATE INDEX ix_com_history_year_no ON public.com_history USING btree (year_no DESC, sort_order)`; `CREATE UNIQUE INDEX uq_com_history_year_no ON public.com_history USING btree (year_no)`

### `com_history_event`

- PK/UNIQUE: `com_history_event_pkey` PRIMARY KEY (event_id)
- FK: `fk_com_history_event_history` FOREIGN KEY (history_id) REFERENCES com_history(history_id) ON DELETE CASCADE
- 인덱스: `CREATE UNIQUE INDEX com_history_event_pkey ON public.com_history_event USING btree (event_id)`; `CREATE INDEX ix_com_history_event_history ON public.com_history_event USING btree (history_id, sort_order)`

### `com_post`

- PK/UNIQUE: `official_sermon_pkey` PRIMARY KEY (post_id); `uq_official_sermon_uid` UNIQUE (post_uuid)
- FK: 없음
- 인덱스: `CREATE INDEX idx_official_sermon_group ON public.com_post USING btree (group_id, order_no)`; `CREATE INDEX idx_post_is_notice ON public.com_post USING btree (is_notice) WHERE ((is_deleted = false) AND (is_notice = true))`; `CREATE INDEX idx_post_menu_key ON public.com_post USING btree (menu_key) WHERE (is_deleted = false)`; `CREATE INDEX idx_post_metadata_gin ON public.com_post USING gin (metadata jsonb_path_ops)`; `CREATE INDEX idx_post_popup_dates ON public.com_post USING btree (popup_start_dt, popup_end_dt) WHERE ((is_deleted = false) AND (is_popup = true))`; `CREATE INDEX idx_post_template ON public.com_post USING btree (template_code) WHERE (is_deleted = false)`; `CREATE INDEX ix_official_sermon_author_live ON public.com_post USING btree (author_id) WHERE (is_deleted = false)`; `CREATE INDEX ix_official_sermon_content_text_trgm ON public.com_post USING gin (content_text gin_trgm_ops)`; `CREATE INDEX ix_official_sermon_date ON public.com_post USING btree (sermon_date DESC)`; `CREATE INDEX ix_official_sermon_status_live ON public.com_post USING btree (status) WHERE (is_deleted = false)`; `CREATE INDEX ix_official_sermon_title_trgm ON public.com_post USING gin (title gin_trgm_ops)`; `CREATE UNIQUE INDEX official_sermon_pkey ON public.com_post USING btree (post_id)`; `CREATE UNIQUE INDEX uq_official_sermon_uid ON public.com_post USING btree (post_uuid)`
- 타입/NULL 차이: `deleted_at`: `timestamp without time zone`, NULL (기준: `timestamp with time zone`, NULL); `created_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NOT NULL); `updated_by`: `character varying(100)`, NOT NULL (기준: `character varying(100)`, NULL); `updated_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NULL)

### `com_post_ai_chunk`

- PK/UNIQUE: `official_sermon_ai_chunk_pkey` PRIMARY KEY (chunk_id); `uq_official_sermon_ai_chunk` UNIQUE (post_id, chunk_no)
- FK: `official_sermon_ai_chunk_sermon_id_fkey` FOREIGN KEY (post_id) REFERENCES com_post(post_id)
- 인덱스: `CREATE INDEX ix_official_sermon_ai_chunk_sermon ON public.com_post_ai_chunk USING btree (post_id)`; `CREATE UNIQUE INDEX official_sermon_ai_chunk_pkey ON public.com_post_ai_chunk USING btree (chunk_id)`; `CREATE UNIQUE INDEX uq_official_sermon_ai_chunk ON public.com_post_ai_chunk USING btree (post_id, chunk_no)`
- 타입/NULL 차이: `created_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NOT NULL)

### `com_post_revision`

- PK/UNIQUE: `official_sermon_revision_pkey` PRIMARY KEY (revision_id); `uq_official_sermon_revision` UNIQUE (post_id, revision_no)
- FK: `official_sermon_revision_sermon_id_fkey` FOREIGN KEY (post_id) REFERENCES com_post(post_id)
- 인덱스: `CREATE UNIQUE INDEX official_sermon_revision_pkey ON public.com_post_revision USING btree (revision_id)`; `CREATE UNIQUE INDEX uq_official_sermon_revision ON public.com_post_revision USING btree (post_id, revision_no)`

### `hrm_assignment`

- PK/UNIQUE: `hrm_assignment_pkey` PRIMARY KEY (assignment_key)
- FK: `fk_hrm_assignment_concurrent` FOREIGN KEY (person_key, concurrent_key) REFERENCES hrm_concurrent_person(person_key, concurrent_key) [선두 인덱스 미확인]; `fk_hrm_assignment_dispatch_country_code` FOREIGN KEY (dispatch_country_code) REFERENCES sys_country_code(country_code) ON UPDATE CASCADE ON DELETE SET NULL; `fk_hrm_assignment_employment` FOREIGN KEY (employment_type_code) REFERENCES com_code(code) [선두 인덱스 미확인]; `fk_hrm_assignment_grade` FOREIGN KEY (grade_code) REFERENCES com_code(code); `fk_hrm_assignment_job` FOREIGN KEY (job_title_code) REFERENCES com_code(code) [선두 인덱스 미확인]; `fk_hrm_assignment_person_key` FOREIGN KEY (person_key) REFERENCES hrm_person(person_key) ON UPDATE CASCADE ON DELETE CASCADE; `fk_hrm_assignment_position` FOREIGN KEY (position_code) REFERENCES com_code(code) [선두 인덱스 미확인]; `fk_hrm_assignment_type` FOREIGN KEY (assignment_type_code) REFERENCES com_code(code)
- 인덱스: `CREATE UNIQUE INDEX hrm_assignment_pkey ON public.hrm_assignment USING btree (assignment_key)`; `CREATE INDEX idx_hrm_assignment_assignment_date ON public.hrm_assignment USING btree (assignment_date)`; `CREATE INDEX idx_hrm_assignment_assignment_type_code ON public.hrm_assignment USING btree (assignment_type_code)`; `CREATE INDEX idx_hrm_assignment_del_yn ON public.hrm_assignment USING btree (del_yn)`; `CREATE INDEX idx_hrm_assignment_dispatch_country_code ON public.hrm_assignment USING btree (dispatch_country_code)`; `CREATE INDEX idx_hrm_assignment_employee_no ON public.hrm_assignment USING btree (employee_no)`; `CREATE INDEX idx_hrm_assignment_grade_code ON public.hrm_assignment USING btree (grade_code)`; `CREATE INDEX idx_hrm_assignment_person_key ON public.hrm_assignment USING btree (person_key)`; `CREATE INDEX ix_hrm_assignment_due ON public.hrm_assignment USING btree (person_key, concurrent_key, assignment_date DESC, assignment_order DESC) WHERE (del_yn = 'N'::bpchar)`; `CREATE UNIQUE INDEX uq_hrm_assignment_concurrent_order ON public.hrm_assignment USING btree (concurrent_key, assignment_date, assignment_order) WHERE ((del_yn = 'N'::bpchar) AND (concurrent_key IS NOT NULL))`; `CREATE UNIQUE INDEX uq_hrm_assignment_main_order ON public.hrm_assignment USING btree (person_key, assignment_date, assignment_order) WHERE ((del_yn = 'N'::bpchar) AND (concurrent_key IS NULL))`

### `hrm_career`

- PK/UNIQUE: `hrm_career_pkey` PRIMARY KEY (career_key)
- FK: `fk_hrm_career_person_key` FOREIGN KEY (person_key) REFERENCES hrm_person(person_key) ON UPDATE CASCADE ON DELETE CASCADE
- 인덱스: `CREATE UNIQUE INDEX hrm_career_pkey ON public.hrm_career USING btree (career_key)`; `CREATE INDEX idx_hrm_career_del_yn ON public.hrm_career USING btree (del_yn)`; `CREATE INDEX idx_hrm_career_employee_no ON public.hrm_career USING btree (employee_no)`; `CREATE INDEX idx_hrm_career_hire_date ON public.hrm_career USING btree (hire_date)`; `CREATE INDEX idx_hrm_career_person_key ON public.hrm_career USING btree (person_key)`; `CREATE INDEX idx_hrm_career_retire_date ON public.hrm_career USING btree (retire_date)`

### `hrm_concurrent_person`

- PK/UNIQUE: `hrm_concurrent_person_employee_no_key` UNIQUE (employee_no); `hrm_concurrent_person_pkey` PRIMARY KEY (concurrent_key); `uq_hrm_concurrent_person_identity` UNIQUE (person_key, concurrent_key); `uq_hrm_concurrent_person_number` UNIQUE (person_key, concurrent_number)
- FK: `hrm_concurrent_person_person_key_fkey` FOREIGN KEY (person_key) REFERENCES hrm_person(person_key)
- 인덱스: `CREATE UNIQUE INDEX hrm_concurrent_person_employee_no_key ON public.hrm_concurrent_person USING btree (employee_no)`; `CREATE UNIQUE INDEX hrm_concurrent_person_pkey ON public.hrm_concurrent_person USING btree (concurrent_key)`; `CREATE INDEX ix_hrm_concurrent_person_person ON public.hrm_concurrent_person USING btree (person_key)`; `CREATE UNIQUE INDEX uq_hrm_concurrent_person_identity ON public.hrm_concurrent_person USING btree (person_key, concurrent_key)`; `CREATE UNIQUE INDEX uq_hrm_concurrent_person_number ON public.hrm_concurrent_person USING btree (person_key, concurrent_number)`

### `hrm_department`

- PK/UNIQUE: `pk_hrm_department` PRIMARY KEY (tenant_id, branch_id, department_key); `uq_hrm_department_code` UNIQUE (tenant_id, branch_id, reorganization_key, department_code); `uq_hrm_department_external_code` UNIQUE (tenant_id, branch_id, reorganization_key, external_department_code); `uq_hrm_department_reorganization_key` UNIQUE (tenant_id, branch_id, reorganization_key, department_key)
- FK: `fk_hrm_department_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_department_chief` FOREIGN KEY (tenant_id, branch_id, chief_employee_no) REFERENCES hrm_employee(tenant_id, branch_id, employee_no); `fk_hrm_department_parent` FOREIGN KEY (tenant_id, branch_id, reorganization_key, parent_department_key) REFERENCES hrm_department(tenant_id, branch_id, reorganization_key, department_key) DEFERRABLE INITIALLY DEFERRED; `fk_hrm_department_reorganization` FOREIGN KEY (tenant_id, branch_id, reorganization_key) REFERENCES hrm_reorganization(tenant_id, branch_id, reorganization_key)
- 인덱스: `CREATE INDEX idx_hrm_department_chief ON public.hrm_department USING btree (tenant_id, branch_id, chief_employee_no)`; `CREATE INDEX idx_hrm_department_parent ON public.hrm_department USING btree (tenant_id, branch_id, reorganization_key, parent_department_key, sort_order)`; `CREATE UNIQUE INDEX pk_hrm_department ON public.hrm_department USING btree (tenant_id, branch_id, department_key)`; `CREATE UNIQUE INDEX uq_hrm_department_code ON public.hrm_department USING btree (tenant_id, branch_id, reorganization_key, department_code)`; `CREATE UNIQUE INDEX uq_hrm_department_external_code ON public.hrm_department USING btree (tenant_id, branch_id, reorganization_key, external_department_code)`; `CREATE UNIQUE INDEX uq_hrm_department_reorganization_key ON public.hrm_department USING btree (tenant_id, branch_id, reorganization_key, department_key)`

### `hrm_department_history`

- PK/UNIQUE: `pk_hrm_department_history` PRIMARY KEY (tenant_id, branch_id, department_history_key)
- FK: `fk_hrm_department_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_department_history_changed` FOREIGN KEY (tenant_id, branch_id, changed_department_key) REFERENCES hrm_department(tenant_id, branch_id, department_key); `fk_hrm_department_history_original` FOREIGN KEY (tenant_id, branch_id, original_department_key) REFERENCES hrm_department(tenant_id, branch_id, department_key); `fk_hrm_department_history_reorganization` FOREIGN KEY (tenant_id, branch_id, reorganization_key) REFERENCES hrm_reorganization(tenant_id, branch_id, reorganization_key)
- 인덱스: `CREATE INDEX idx_hrm_department_history_changed ON public.hrm_department_history USING btree (tenant_id, branch_id, changed_department_key)`; `CREATE INDEX idx_hrm_department_history_original ON public.hrm_department_history USING btree (tenant_id, branch_id, original_department_key)`; `CREATE INDEX idx_hrm_department_history_reorganization ON public.hrm_department_history USING btree (tenant_id, branch_id, reorganization_key)`; `CREATE UNIQUE INDEX pk_hrm_department_history ON public.hrm_department_history USING btree (tenant_id, branch_id, department_history_key)`

### `hrm_education`

- PK/UNIQUE: `hrm_education_pkey` PRIMARY KEY (education_key)
- FK: `fk_hrm_education_country_code` FOREIGN KEY (country_code) REFERENCES sys_country_code(country_code) ON UPDATE CASCADE ON DELETE SET NULL [선두 인덱스 미확인]; `fk_hrm_education_person_key` FOREIGN KEY (person_key) REFERENCES hrm_person(person_key) ON UPDATE CASCADE ON DELETE CASCADE
- 인덱스: `CREATE UNIQUE INDEX hrm_education_pkey ON public.hrm_education USING btree (education_key)`; `CREATE INDEX idx_hrm_education_del_yn ON public.hrm_education USING btree (del_yn)`; `CREATE INDEX idx_hrm_education_employee_no ON public.hrm_education USING btree (employee_no)`; `CREATE INDEX idx_hrm_education_is_final_education ON public.hrm_education USING btree (is_final_education)`; `CREATE INDEX idx_hrm_education_person_key ON public.hrm_education USING btree (person_key)`; `CREATE INDEX idx_hrm_education_school_type_code ON public.hrm_education USING btree (school_type_code)`

### `hrm_employee`

- PK/UNIQUE: `pk_hrm_employee` PRIMARY KEY (tenant_id, branch_id, person_key); `uq_hrm_employee_employee_no` UNIQUE (tenant_id, branch_id, employee_no)
- FK: `fk_hrm_employee_applied_assignment` FOREIGN KEY (tenant_id, branch_id, person_key, applied_assignment_key) REFERENCES hrm_person_assignment(tenant_id, branch_id, person_key, assignment_key) DEFERRABLE INITIALLY DEFERRED [선두 인덱스 미확인]; `fk_hrm_employee_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_employee_employment` FOREIGN KEY (tenant_id, branch_id, employment_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_employee_grade` FOREIGN KEY (tenant_id, branch_id, grade_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_employee_job` FOREIGN KEY (tenant_id, branch_id, job_title_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_employee_position` FOREIGN KEY (tenant_id, branch_id, position_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_employee_status` FOREIGN KEY (tenant_id, branch_id, service_status_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX idx_hrm_employee_applied_assignment ON public.hrm_employee USING btree (tenant_id, branch_id, applied_assignment_key) WHERE (applied_assignment_key IS NOT NULL)`; `CREATE INDEX idx_hrm_employee_department ON public.hrm_employee USING btree (tenant_id, branch_id, department_code)`; `CREATE INDEX idx_hrm_employee_name ON public.hrm_employee USING btree (tenant_id, branch_id, name_ko)`; `CREATE UNIQUE INDEX pk_hrm_employee ON public.hrm_employee USING btree (tenant_id, branch_id, person_key)`; `CREATE UNIQUE INDEX uq_hrm_employee_employee_no ON public.hrm_employee USING btree (tenant_id, branch_id, employee_no)`

### `hrm_employee_import_history`

- PK/UNIQUE: `pk_hrm_employee_import_history` PRIMARY KEY (tenant_id, branch_id, person_key); `uq_hrm_employee_import_history_source` UNIQUE (source_system, source_person_key)
- FK: `fk_hrm_employee_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_employee_import_history_employee` FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES hrm_employee(tenant_id, branch_id, person_key)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_employee_import_history ON public.hrm_employee_import_history USING btree (tenant_id, branch_id, person_key)`; `CREATE UNIQUE INDEX uq_hrm_employee_import_history_source ON public.hrm_employee_import_history USING btree (source_system, source_person_key)`

### `hrm_org_dept`

- PK/UNIQUE: `hrm_org_dept_pkey` PRIMARY KEY (dept_key)
- FK: `fk_hrm_org_dept_reorg_key` FOREIGN KEY (reorg_key) REFERENCES hrm_org_reorg(reorg_key) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE UNIQUE INDEX hrm_org_dept_pkey ON public.hrm_org_dept USING btree (dept_key)`; `CREATE INDEX ix_hrm_org_dept_chef_emp_no ON public.hrm_org_dept USING btree (chef_emp_no)`; `CREATE INDEX ix_hrm_org_dept_dept_nm_trgm ON public.hrm_org_dept USING gin (dept_nm gin_trgm_ops)`; `CREATE INDEX ix_hrm_org_dept_eng_dept_nm_trgm ON public.hrm_org_dept USING gin (eng_dept_nm gin_trgm_ops)`; `CREATE INDEX ix_hrm_org_dept_parent_dept_key ON public.hrm_org_dept USING btree (parent_dept_key, dept_level, dept_cd)`; `CREATE INDEX ix_hrm_org_dept_reorg_key ON public.hrm_org_dept USING btree (reorg_key, dept_level, dept_cd)`; `CREATE INDEX ix_hrm_org_dept_sibling_order ON public.hrm_org_dept USING btree (reorg_key, parent_dept_key, sort_order, dept_cd)`; `CREATE UNIQUE INDEX uq_hrm_org_dept_dept_cd ON public.hrm_org_dept USING btree (reorg_key, dept_cd)`; `CREATE UNIQUE INDEX uq_hrm_org_dept_dept_sys_cd ON public.hrm_org_dept USING btree (reorg_key, dept_sys_cd)`

### `hrm_org_dept_hist`

- PK/UNIQUE: `hrm_org_dept_hist_pkey` PRIMARY KEY (dept_hist_key)
- FK: `fk_hrm_org_dept_hist_chg_dept_key` FOREIGN KEY (chg_dept_key) REFERENCES hrm_org_dept(dept_key) DEFERRABLE INITIALLY DEFERRED [선두 인덱스 미확인]; `fk_hrm_org_dept_hist_org_dept_key` FOREIGN KEY (org_dept_key) REFERENCES hrm_org_dept(dept_key) DEFERRABLE INITIALLY DEFERRED [선두 인덱스 미확인]; `fk_hrm_org_dept_hist_reorg_key` FOREIGN KEY (reorg_key) REFERENCES hrm_org_reorg(reorg_key) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE UNIQUE INDEX hrm_org_dept_hist_pkey ON public.hrm_org_dept_hist USING btree (dept_hist_key)`; `CREATE INDEX ix_hrm_org_dept_hist_chg_dept_cd ON public.hrm_org_dept_hist USING btree (chg_dept_cd, chg_dept_level)`; `CREATE INDEX ix_hrm_org_dept_hist_org_dept_cd ON public.hrm_org_dept_hist USING btree (org_dept_cd, org_dept_level)`; `CREATE INDEX ix_hrm_org_dept_hist_reorg_key ON public.hrm_org_dept_hist USING btree (reorg_key, change_type_cd, reg_dtm DESC)`

### `hrm_org_reorg`

- PK/UNIQUE: `hrm_org_reorg_pkey` PRIMARY KEY (reorg_key)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX hrm_org_reorg_pkey ON public.hrm_org_reorg USING btree (reorg_key)`; `CREATE INDEX ix_hrm_org_reorg_active_date ON public.hrm_org_reorg USING btree (reorg_dt DESC) WHERE ((conf_yn = 'Y'::bpchar) AND (use_yn = 'Y'::bpchar))`; `CREATE INDEX ix_hrm_org_reorg_use_yn ON public.hrm_org_reorg USING btree (use_yn, reorg_dt DESC)`; `CREATE UNIQUE INDEX uq_hrm_org_reorg_reorg_dt ON public.hrm_org_reorg USING btree (reorg_dt)`

### `hrm_person`

- PK/UNIQUE: `hrm_person_pkey` PRIMARY KEY (person_key)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX hrm_person_pkey ON public.hrm_person USING btree (person_key)`; `CREATE INDEX ix_hrm_person_ai_profile_gin ON public.hrm_person USING gin (ai_profile)`; `CREATE INDEX ix_hrm_person_birth_date ON public.hrm_person USING btree (birth_date)`; `CREATE INDEX ix_hrm_person_dept_cd ON public.hrm_person USING btree (dept_cd)`; `CREATE INDEX ix_hrm_person_extra_attributes_gin ON public.hrm_person USING gin (extra_attributes)`; `CREATE INDEX ix_hrm_person_hire_date ON public.hrm_person USING btree (hire_date)`; `CREATE INDEX ix_hrm_person_name_en_trgm ON public.hrm_person USING gin (name_en gin_trgm_ops)`; `CREATE INDEX ix_hrm_person_name_ko ON public.hrm_person USING btree (name_ko)`; `CREATE INDEX ix_hrm_person_name_ko_trgm ON public.hrm_person USING gin (name_ko gin_trgm_ops)`; `CREATE INDEX ix_hrm_person_reg_dtm ON public.hrm_person USING btree (reg_dtm DESC)`; `CREATE UNIQUE INDEX uq_hrm_person_employee_no ON public.hrm_person USING btree (employee_no)`

### `hrm_person_assignment`

- PK/UNIQUE: `pk_hrm_person_assignment` PRIMARY KEY (tenant_id, branch_id, assignment_key); `uq_hrm_person_assignment_concurrent` UNIQUE (tenant_id, branch_id, person_key, concurrent_key, assignment_key); `uq_hrm_person_assignment_owner` UNIQUE (tenant_id, branch_id, person_key, assignment_key)
- FK: `fk_hrm_person_assignment_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_assignment_concurrent` FOREIGN KEY (tenant_id, branch_id, person_key, concurrent_key) REFERENCES hrm_person_concurrent(tenant_id, branch_id, person_key, concurrent_key); `fk_hrm_person_assignment_country` FOREIGN KEY (tenant_id, branch_id, dispatch_country_code) REFERENCES sys_country(tenant_id, branch_id, country_code) [선두 인덱스 미확인]; `fk_hrm_person_assignment_department` FOREIGN KEY (tenant_id, branch_id, department_key) REFERENCES hrm_department(tenant_id, branch_id, department_key); `fk_hrm_person_assignment_employment` FOREIGN KEY (tenant_id, branch_id, employment_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_assignment_grade` FOREIGN KEY (tenant_id, branch_id, grade_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_assignment_job` FOREIGN KEY (tenant_id, branch_id, job_title_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_assignment_person` FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES hrm_employee(tenant_id, branch_id, person_key); `fk_hrm_person_assignment_position` FOREIGN KEY (tenant_id, branch_id, position_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_assignment_type` FOREIGN KEY (tenant_id, branch_id, assignment_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX idx_hrm_person_assignment_department ON public.hrm_person_assignment USING btree (tenant_id, branch_id, department_key)`; `CREATE INDEX idx_hrm_person_assignment_due ON public.hrm_person_assignment USING btree (tenant_id, branch_id, person_key, concurrent_key, assignment_date DESC, assignment_order DESC) WHERE (NOT is_deleted)`; `CREATE UNIQUE INDEX pk_hrm_person_assignment ON public.hrm_person_assignment USING btree (tenant_id, branch_id, assignment_key)`; `CREATE UNIQUE INDEX uidx_hrm_person_assignment_concurrent_order ON public.hrm_person_assignment USING btree (tenant_id, branch_id, concurrent_key, assignment_date, assignment_order) WHERE ((NOT is_deleted) AND (concurrent_key IS NOT NULL))`; `CREATE UNIQUE INDEX uidx_hrm_person_assignment_main_order ON public.hrm_person_assignment USING btree (tenant_id, branch_id, person_key, assignment_date, assignment_order) WHERE ((NOT is_deleted) AND (concurrent_key IS NULL))`; `CREATE UNIQUE INDEX uq_hrm_person_assignment_concurrent ON public.hrm_person_assignment USING btree (tenant_id, branch_id, person_key, concurrent_key, assignment_key)`; `CREATE UNIQUE INDEX uq_hrm_person_assignment_owner ON public.hrm_person_assignment USING btree (tenant_id, branch_id, person_key, assignment_key)`

### `hrm_person_assignment_import_history`

- PK/UNIQUE: `pk_hrm_person_assignment_import_history` PRIMARY KEY (tenant_id, branch_id, assignment_key); `uq_hrm_person_assignment_import_source` UNIQUE (source_system, source_assignment_key)
- FK: `fk_hrm_person_assignment_import_assignment` FOREIGN KEY (tenant_id, branch_id, assignment_key) REFERENCES hrm_person_assignment(tenant_id, branch_id, assignment_key); `fk_hrm_person_assignment_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_person_assignment_import_history ON public.hrm_person_assignment_import_history USING btree (tenant_id, branch_id, assignment_key)`; `CREATE UNIQUE INDEX uq_hrm_person_assignment_import_source ON public.hrm_person_assignment_import_history USING btree (source_system, source_assignment_key)`

### `hrm_person_career`

- PK/UNIQUE: `pk_hrm_person_career` PRIMARY KEY (tenant_id, branch_id, career_key)
- FK: `fk_hrm_person_career_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_career_employment` FOREIGN KEY (tenant_id, branch_id, employment_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_career_person` FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES hrm_employee(tenant_id, branch_id, person_key)
- 인덱스: `CREATE INDEX idx_hrm_person_career_person ON public.hrm_person_career USING btree (tenant_id, branch_id, person_key)`; `CREATE UNIQUE INDEX pk_hrm_person_career ON public.hrm_person_career USING btree (tenant_id, branch_id, career_key)`

### `hrm_person_career_import_history`

- PK/UNIQUE: `pk_hrm_person_career_import_history` PRIMARY KEY (tenant_id, branch_id, career_key); `uq_hrm_person_career_import_source` UNIQUE (source_system, source_career_key)
- FK: `fk_hrm_person_career_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_career_import_career` FOREIGN KEY (tenant_id, branch_id, career_key) REFERENCES hrm_person_career(tenant_id, branch_id, career_key)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_person_career_import_history ON public.hrm_person_career_import_history USING btree (tenant_id, branch_id, career_key)`; `CREATE UNIQUE INDEX uq_hrm_person_career_import_source ON public.hrm_person_career_import_history USING btree (source_system, source_career_key)`

### `hrm_person_concurrent`

- PK/UNIQUE: `pk_hrm_person_concurrent` PRIMARY KEY (tenant_id, branch_id, concurrent_key); `uq_hrm_person_concurrent_employee_no` UNIQUE (tenant_id, branch_id, concurrent_employee_no); `uq_hrm_person_concurrent_identity` UNIQUE (tenant_id, branch_id, person_key, concurrent_key); `uq_hrm_person_concurrent_number` UNIQUE (tenant_id, branch_id, person_key, concurrent_number)
- FK: `fk_hrm_person_concurrent_applied_assignment` FOREIGN KEY (tenant_id, branch_id, person_key, concurrent_key, applied_assignment_key) REFERENCES hrm_person_assignment(tenant_id, branch_id, person_key, concurrent_key, assignment_key) DEFERRABLE INITIALLY DEFERRED [선두 인덱스 미확인]; `fk_hrm_person_concurrent_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_concurrent_employment` FOREIGN KEY (tenant_id, branch_id, employment_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_concurrent_grade` FOREIGN KEY (tenant_id, branch_id, grade_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_concurrent_job` FOREIGN KEY (tenant_id, branch_id, job_title_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_concurrent_person` FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES hrm_employee(tenant_id, branch_id, person_key); `fk_hrm_person_concurrent_position` FOREIGN KEY (tenant_id, branch_id, position_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_concurrent_status` FOREIGN KEY (tenant_id, branch_id, service_status_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX idx_hrm_person_concurrent_applied_assignment ON public.hrm_person_concurrent USING btree (tenant_id, branch_id, applied_assignment_key) WHERE (applied_assignment_key IS NOT NULL)`; `CREATE UNIQUE INDEX pk_hrm_person_concurrent ON public.hrm_person_concurrent USING btree (tenant_id, branch_id, concurrent_key)`; `CREATE UNIQUE INDEX uq_hrm_person_concurrent_employee_no ON public.hrm_person_concurrent USING btree (tenant_id, branch_id, concurrent_employee_no)`; `CREATE UNIQUE INDEX uq_hrm_person_concurrent_identity ON public.hrm_person_concurrent USING btree (tenant_id, branch_id, person_key, concurrent_key)`; `CREATE UNIQUE INDEX uq_hrm_person_concurrent_number ON public.hrm_person_concurrent USING btree (tenant_id, branch_id, person_key, concurrent_number)`

### `hrm_person_concurrent_import_history`

- PK/UNIQUE: `pk_hrm_person_concurrent_import_history` PRIMARY KEY (tenant_id, branch_id, concurrent_key); `uq_hrm_person_concurrent_import_source` UNIQUE (source_system, source_concurrent_key)
- FK: `fk_hrm_person_concurrent_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_concurrent_import_concurrent` FOREIGN KEY (tenant_id, branch_id, concurrent_key) REFERENCES hrm_person_concurrent(tenant_id, branch_id, concurrent_key)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_person_concurrent_import_history ON public.hrm_person_concurrent_import_history USING btree (tenant_id, branch_id, concurrent_key)`; `CREATE UNIQUE INDEX uq_hrm_person_concurrent_import_source ON public.hrm_person_concurrent_import_history USING btree (source_system, source_concurrent_key)`

### `hrm_person_education`

- PK/UNIQUE: `pk_hrm_person_education` PRIMARY KEY (tenant_id, branch_id, education_key)
- FK: `fk_hrm_person_education_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_education_country` FOREIGN KEY (tenant_id, branch_id, country_code) REFERENCES sys_country(tenant_id, branch_id, country_code); `fk_hrm_person_education_degree` FOREIGN KEY (tenant_id, branch_id, degree_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_education_field` FOREIGN KEY (tenant_id, branch_id, field_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_education_graduation_status` FOREIGN KEY (tenant_id, branch_id, graduation_status_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]; `fk_hrm_person_education_person` FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES hrm_employee(tenant_id, branch_id, person_key); `fk_hrm_person_education_school_type` FOREIGN KEY (tenant_id, branch_id, school_type_code) REFERENCES com_code_definition(tenant_id, branch_id, code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX idx_hrm_person_education_country ON public.hrm_person_education USING btree (tenant_id, branch_id, country_code)`; `CREATE INDEX idx_hrm_person_education_person ON public.hrm_person_education USING btree (tenant_id, branch_id, person_key)`; `CREATE UNIQUE INDEX pk_hrm_person_education ON public.hrm_person_education USING btree (tenant_id, branch_id, education_key)`; `CREATE UNIQUE INDEX uidx_hrm_person_education_final ON public.hrm_person_education USING btree (tenant_id, branch_id, person_key) WHERE (is_final_education AND (NOT is_deleted))`

### `hrm_person_education_import_history`

- PK/UNIQUE: `pk_hrm_person_education_import_history` PRIMARY KEY (tenant_id, branch_id, education_key); `uq_hrm_person_education_import_source` UNIQUE (source_system, source_education_key)
- FK: `fk_hrm_person_education_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_person_education_import_education` FOREIGN KEY (tenant_id, branch_id, education_key) REFERENCES hrm_person_education(tenant_id, branch_id, education_key)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_person_education_import_history ON public.hrm_person_education_import_history USING btree (tenant_id, branch_id, education_key)`; `CREATE UNIQUE INDEX uq_hrm_person_education_import_source ON public.hrm_person_education_import_history USING btree (source_system, source_education_key)`

### `hrm_reorganization`

- PK/UNIQUE: `pk_hrm_reorganization` PRIMARY KEY (tenant_id, branch_id, reorganization_key); `uq_hrm_reorganization_date` UNIQUE (tenant_id, branch_id, reorganization_date)
- FK: `fk_hrm_reorganization_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_reorganization ON public.hrm_reorganization USING btree (tenant_id, branch_id, reorganization_key)`; `CREATE UNIQUE INDEX uq_hrm_reorganization_date ON public.hrm_reorganization USING btree (tenant_id, branch_id, reorganization_date)`

### `hrm_reorganization_import_history`

- PK/UNIQUE: `pk_hrm_reorganization_import_history` PRIMARY KEY (tenant_id, branch_id, reorganization_key); `uq_hrm_reorganization_import_source` UNIQUE (source_system, source_reorganization_key)
- FK: `fk_hrm_reorganization_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_hrm_reorganization_import_reorg` FOREIGN KEY (tenant_id, branch_id, reorganization_key) REFERENCES hrm_reorganization(tenant_id, branch_id, reorganization_key)
- 인덱스: `CREATE UNIQUE INDEX pk_hrm_reorganization_import_history ON public.hrm_reorganization_import_history USING btree (tenant_id, branch_id, reorganization_key)`; `CREATE UNIQUE INDEX uq_hrm_reorganization_import_source ON public.hrm_reorganization_import_history USING btree (source_system, source_reorganization_key)`

### `hrm_worship_time`

- PK/UNIQUE: `hrm_worship_time_pkey` PRIMARY KEY (time_id)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX hrm_worship_time_pkey ON public.hrm_worship_time USING btree (time_id)`; `CREATE INDEX ix_hrm_worship_time_order ON public.hrm_worship_time USING btree (order_no, sort_order)`

### `org_history_event`

- PK/UNIQUE: `pk_org_history_event` PRIMARY KEY (tenant_id, branch_id, event_id)
- FK: `fk_org_history_event_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_org_history_event_history` FOREIGN KEY (tenant_id, branch_id, history_id) REFERENCES org_history_year(tenant_id, branch_id, history_id)
- 인덱스: `CREATE INDEX idx_org_history_event_history ON public.org_history_event USING btree (tenant_id, branch_id, history_id, sort_order)`; `CREATE UNIQUE INDEX pk_org_history_event ON public.org_history_event USING btree (tenant_id, branch_id, event_id)`

### `org_history_import_history`

- PK/UNIQUE: `pk_org_history_import_history` PRIMARY KEY (tenant_id, branch_id)
- FK: `fk_org_history_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_org_history_import_history ON public.org_history_import_history USING btree (tenant_id, branch_id)`

### `org_history_year`

- PK/UNIQUE: `pk_org_history_year` PRIMARY KEY (tenant_id, branch_id, history_id); `uq_org_history_year_year_no` UNIQUE (tenant_id, branch_id, year_no)
- FK: `fk_org_history_year_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE INDEX idx_org_history_year_order ON public.org_history_year USING btree (tenant_id, branch_id, year_no DESC, sort_order)`; `CREATE UNIQUE INDEX pk_org_history_year ON public.org_history_year USING btree (tenant_id, branch_id, history_id)`; `CREATE UNIQUE INDEX uq_org_history_year_year_no ON public.org_history_year USING btree (tenant_id, branch_id, year_no)`

### `org_profile`

- PK/UNIQUE: `pk_org_profile` PRIMARY KEY (tenant_id, branch_id, profile_id); `uq_org_profile_business_registration_number` UNIQUE (tenant_id, branch_id, business_registration_number)
- FK: `fk_org_profile_tenant_id_branch_id` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_org_profile ON public.org_profile USING btree (tenant_id, branch_id, profile_id)`; `CREATE UNIQUE INDEX uq_org_profile_business_registration_number ON public.org_profile USING btree (tenant_id, branch_id, business_registration_number)`

### `org_profile_import_history`

- PK/UNIQUE: `pk_org_profile_import_history` PRIMARY KEY (tenant_id, branch_id, profile_id)
- FK: `fk_org_profile_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_org_profile_import_history_profile` FOREIGN KEY (tenant_id, branch_id, profile_id) REFERENCES org_profile(tenant_id, branch_id, profile_id)
- 인덱스: `CREATE UNIQUE INDEX pk_org_profile_import_history ON public.org_profile_import_history USING btree (tenant_id, branch_id, profile_id)`

### `sys_access_import_history`

- PK/UNIQUE: `pk_sys_access_import_history` PRIMARY KEY (tenant_id, branch_id, import_id)
- FK: `fk_sys_access_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_access_import_history_source_branch` FOREIGN KEY (source_tenant_id, source_branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_access_import_history_role` FOREIGN KEY (tenant_id, branch_id, role_id) REFERENCES sys_role_definition(tenant_id, branch_id, role_id) [선두 인덱스 미확인]; `fk_sys_access_import_history_user` FOREIGN KEY (tenant_id, branch_id, user_seq) REFERENCES sys_user(tenant_id, branch_id, user_seq) [선두 인덱스 미확인]
- 인덱스: `CREATE UNIQUE INDEX pk_sys_access_import_history ON public.sys_access_import_history USING btree (tenant_id, branch_id, import_id)`

### `sys_branch`

- PK/UNIQUE: `pk_sys_branch` PRIMARY KEY (tenant_id, branch_id)
- FK: `fk_sys_branch_tenant_id` FOREIGN KEY (tenant_id) REFERENCES sys_tenant(tenant_id) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE UNIQUE INDEX pk_sys_branch ON public.sys_branch USING btree (tenant_id, branch_id)`

### `sys_branch_domain`

- PK/UNIQUE: `pk_sys_branch_domain` PRIMARY KEY (tenant_id, branch_id, domain_name); `uq_sys_branch_domain_domain_name` UNIQUE (domain_name)
- FK: `fk_sys_branch_domain_tenant_id_branch_id` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_branch_domain ON public.sys_branch_domain USING btree (tenant_id, branch_id, domain_name)`; `CREATE UNIQUE INDEX uq_sys_branch_domain_domain_name ON public.sys_branch_domain USING btree (domain_name)`

### `sys_country`

- PK/UNIQUE: `pk_sys_country` PRIMARY KEY (tenant_id, branch_id, country_code)
- FK: `fk_sys_country_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE INDEX idx_sys_country_region ON public.sys_country USING btree (tenant_id, branch_id, region_code)`; `CREATE UNIQUE INDEX pk_sys_country ON public.sys_country USING btree (tenant_id, branch_id, country_code)`

### `sys_country_code`

- PK/UNIQUE: `sys_country_code_pkey` PRIMARY KEY (country_code)
- FK: 없음
- 인덱스: `CREATE INDEX idx_sys_country_code_reg_dtm ON public.sys_country_code USING btree (reg_dtm)`; `CREATE INDEX idx_sys_country_code_region_code ON public.sys_country_code USING btree (region_code)`; `CREATE INDEX idx_sys_country_code_use_yn ON public.sys_country_code USING btree (use_yn)`; `CREATE UNIQUE INDEX sys_country_code_pkey ON public.sys_country_code USING btree (country_code)`

### `sys_country_import_history`

- PK/UNIQUE: `pk_sys_country_import_history` PRIMARY KEY (tenant_id, branch_id, country_code)
- FK: `fk_sys_country_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_country_import_history_country` FOREIGN KEY (tenant_id, branch_id, country_code) REFERENCES sys_country(tenant_id, branch_id, country_code)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_country_import_history ON public.sys_country_import_history USING btree (tenant_id, branch_id, country_code)`

### `sys_menu`

- PK/UNIQUE: 없음
- FK: 없음
- 인덱스: `CREATE INDEX sys_menu_menu_id_idx ON public.sys_menu USING btree (menu_id)`

### `sys_program`

- PK/UNIQUE: `sys_program_pkey` PRIMARY KEY (program_id)
- FK: `fk_sys_program_parent` FOREIGN KEY (parent_program_id) REFERENCES sys_program(program_id) ON DELETE RESTRICT [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX ix_sys_program_category_active ON public.sys_program USING btree (category_code, is_active, sort_order)`; `CREATE UNIQUE INDEX sys_program_pkey ON public.sys_program USING btree (program_id)`

### `sys_program_definition`

- PK/UNIQUE: `pk_sys_program_definition` PRIMARY KEY (tenant_id, branch_id, program_id)
- FK: `fk_sys_program_definition_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_program_definition_parent` FOREIGN KEY (tenant_id, branch_id, parent_program_id) REFERENCES sys_program_definition(tenant_id, branch_id, program_id)
- 인덱스: `CREATE INDEX idx_sys_program_definition_parent ON public.sys_program_definition USING btree (tenant_id, branch_id, parent_program_id)`; `CREATE UNIQUE INDEX pk_sys_program_definition ON public.sys_program_definition USING btree (tenant_id, branch_id, program_id)`

### `sys_program_role_permission`

- PK/UNIQUE: `pk_sys_program_role_permission` PRIMARY KEY (tenant_id, branch_id, role_id, program_id)
- FK: `fk_sys_program_role_permission_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_program_role_permission_program` FOREIGN KEY (tenant_id, branch_id, program_id) REFERENCES sys_program_definition(tenant_id, branch_id, program_id); `fk_sys_program_role_permission_role` FOREIGN KEY (tenant_id, branch_id, role_id) REFERENCES sys_role_definition(tenant_id, branch_id, role_id)
- 인덱스: `CREATE INDEX idx_sys_program_role_permission_program ON public.sys_program_role_permission USING btree (tenant_id, branch_id, program_id)`; `CREATE UNIQUE INDEX pk_sys_program_role_permission ON public.sys_program_role_permission USING btree (tenant_id, branch_id, role_id, program_id)`

### `sys_role`

- PK/UNIQUE: `sys_role_pkey` PRIMARY KEY (role_id)
- FK: 없음
- 인덱스: `CREATE INDEX ix_sys_role_active_sort ON public.sys_role USING btree (is_active, sort_order)`; `CREATE UNIQUE INDEX sys_role_pkey ON public.sys_role USING btree (role_id)`

### `sys_role_definition`

- PK/UNIQUE: `pk_sys_role_definition` PRIMARY KEY (tenant_id, branch_id, role_id)
- FK: `fk_sys_role_definition_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_role_definition ON public.sys_role_definition USING btree (tenant_id, branch_id, role_id)`

### `sys_role_program_permission`

- PK/UNIQUE: `sys_role_program_permission_pkey` PRIMARY KEY (role_id, program_id)
- FK: `fk_sys_role_program_permission_program` FOREIGN KEY (program_id) REFERENCES sys_program(program_id) ON DELETE CASCADE; `fk_sys_role_program_permission_role` FOREIGN KEY (role_id) REFERENCES sys_role(role_id) ON DELETE CASCADE
- 인덱스: `CREATE INDEX ix_sys_role_program_permission_program ON public.sys_role_program_permission USING btree (program_id, can_read, can_write, can_update, can_delete)`; `CREATE UNIQUE INDEX sys_role_program_permission_pkey ON public.sys_role_program_permission USING btree (role_id, program_id)`

### `sys_scheduler_business_hold`

- PK/UNIQUE: `sys_scheduler_business_hold_pkey` PRIMARY KEY (hold_id)
- FK: 없음
- 인덱스: `CREATE INDEX ix_sys_scheduler_business_hold_range ON public.sys_scheduler_business_hold USING btree (business_code, hold_start_at, hold_end_at) WHERE ((is_active = true) AND (is_deleted = false))`; `CREATE UNIQUE INDEX sys_scheduler_business_hold_pkey ON public.sys_scheduler_business_hold USING btree (hold_id)`

### `sys_scheduler_definition`

- PK/UNIQUE: `pk_sys_scheduler_definition` PRIMARY KEY (tenant_id, branch_id, job_code)
- FK: `fk_sys_scheduler_definition_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_scheduler_definition ON public.sys_scheduler_definition USING btree (tenant_id, branch_id, job_code)`

### `sys_scheduler_execution`

- PK/UNIQUE: `pk_sys_scheduler_execution` PRIMARY KEY (tenant_id, branch_id, history_id); `uq_sys_scheduler_execution_run` UNIQUE (tenant_id, branch_id, job_code, run_token)
- FK: `fk_sys_scheduler_execution_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_scheduler_execution_job` FOREIGN KEY (tenant_id, branch_id, job_code) REFERENCES sys_scheduler_definition(tenant_id, branch_id, job_code)
- 인덱스: `CREATE INDEX idx_sys_scheduler_execution_job_started ON public.sys_scheduler_execution USING btree (tenant_id, branch_id, job_code, started_at DESC)`; `CREATE UNIQUE INDEX pk_sys_scheduler_execution ON public.sys_scheduler_execution USING btree (tenant_id, branch_id, history_id)`; `CREATE UNIQUE INDEX uq_sys_scheduler_execution_run ON public.sys_scheduler_execution USING btree (tenant_id, branch_id, job_code, run_token)`

### `sys_scheduler_history`

- PK/UNIQUE: `sys_scheduler_history_pkey` PRIMARY KEY (history_id)
- FK: `fk_sys_scheduler_history_job` FOREIGN KEY (job_code) REFERENCES sys_scheduler_job(job_code)
- 인덱스: `CREATE INDEX ix_sys_scheduler_history_job_started ON public.sys_scheduler_history USING btree (job_code, started_at DESC)`; `CREATE UNIQUE INDEX sys_scheduler_history_pkey ON public.sys_scheduler_history USING btree (history_id)`

### `sys_scheduler_hold`

- PK/UNIQUE: `pk_sys_scheduler_hold` PRIMARY KEY (tenant_id, branch_id, hold_id)
- FK: `fk_sys_scheduler_hold_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE INDEX idx_sys_scheduler_hold_range ON public.sys_scheduler_hold USING btree (tenant_id, branch_id, business_code, hold_start_at, hold_end_at) WHERE (is_active AND (NOT is_deleted))`; `CREATE UNIQUE INDEX pk_sys_scheduler_hold ON public.sys_scheduler_hold USING btree (tenant_id, branch_id, hold_id)`

### `sys_scheduler_import_history`

- PK/UNIQUE: `pk_sys_scheduler_import_history` PRIMARY KEY (tenant_id, branch_id, source_system); `uq_sys_scheduler_import_history_source` UNIQUE (source_system)
- FK: `fk_sys_scheduler_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_scheduler_import_history ON public.sys_scheduler_import_history USING btree (tenant_id, branch_id, source_system)`; `CREATE UNIQUE INDEX uq_sys_scheduler_import_history_source ON public.sys_scheduler_import_history USING btree (source_system)`

### `sys_scheduler_job`

- PK/UNIQUE: `sys_scheduler_job_pkey` PRIMARY KEY (job_code)
- FK: 없음
- 인덱스: `CREATE UNIQUE INDEX sys_scheduler_job_pkey ON public.sys_scheduler_job USING btree (job_code)`

### `sys_scheduler_pause`

- PK/UNIQUE: `sys_scheduler_pause_pkey` PRIMARY KEY (pause_id)
- FK: `fk_sys_scheduler_pause_job` FOREIGN KEY (job_code) REFERENCES sys_scheduler_job(job_code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX ix_sys_scheduler_pause_job_range ON public.sys_scheduler_pause USING btree (job_code, pause_start_at, pause_end_at) WHERE ((is_active = true) AND (is_deleted = false))`; `CREATE UNIQUE INDEX sys_scheduler_pause_pkey ON public.sys_scheduler_pause USING btree (pause_id)`

### `sys_scheduler_suspension`

- PK/UNIQUE: `pk_sys_scheduler_suspension` PRIMARY KEY (tenant_id, branch_id, pause_id)
- FK: `fk_sys_scheduler_suspension_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_scheduler_suspension_job` FOREIGN KEY (tenant_id, branch_id, job_code) REFERENCES sys_scheduler_definition(tenant_id, branch_id, job_code) [선두 인덱스 미확인]
- 인덱스: `CREATE INDEX idx_sys_scheduler_suspension_range ON public.sys_scheduler_suspension USING btree (tenant_id, branch_id, job_code, pause_start_at, pause_end_at) WHERE (is_active AND (NOT is_deleted))`; `CREATE UNIQUE INDEX pk_sys_scheduler_suspension ON public.sys_scheduler_suspension USING btree (tenant_id, branch_id, pause_id)`

### `sys_tenant`

- PK/UNIQUE: `pk_sys_tenant` PRIMARY KEY (tenant_id, branch_id); `uq_sys_tenant_tenant_id` UNIQUE (tenant_id)
- FK: `fk_sys_tenant_tenant_id_branch_id` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id) DEFERRABLE INITIALLY DEFERRED
- 인덱스: `CREATE UNIQUE INDEX pk_sys_tenant ON public.sys_tenant USING btree (tenant_id, branch_id)`; `CREATE UNIQUE INDEX uq_sys_tenant_tenant_id ON public.sys_tenant USING btree (tenant_id)`

### `sys_terms_policy`

- PK/UNIQUE: `pk_sys_terms_policy` PRIMARY KEY (tenant_id, branch_id, terms_id); `uq_sys_terms_policy_version` UNIQUE (tenant_id, branch_id, terms_type, terms_version)
- FK: `fk_sys_terms_policy_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE INDEX idx_sys_terms_policy_active ON public.sys_terms_policy USING btree (tenant_id, branch_id, terms_type, is_active, effective_from, terms_id)`; `CREATE UNIQUE INDEX pk_sys_terms_policy ON public.sys_terms_policy USING btree (tenant_id, branch_id, terms_id)`; `CREATE UNIQUE INDEX uq_sys_terms_policy_version ON public.sys_terms_policy USING btree (tenant_id, branch_id, terms_type, terms_version)`

### `sys_terms_policy_import_history`

- PK/UNIQUE: `pk_sys_terms_policy_import_history` PRIMARY KEY (tenant_id, branch_id, terms_id); `uq_sys_terms_policy_import_source` UNIQUE (tenant_id, branch_id, source_system, source_terms_id)
- FK: `fk_sys_terms_policy_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_terms_policy_import_history_policy` FOREIGN KEY (tenant_id, branch_id, terms_id) REFERENCES sys_terms_policy(tenant_id, branch_id, terms_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_terms_policy_import_history ON public.sys_terms_policy_import_history USING btree (tenant_id, branch_id, terms_id)`; `CREATE UNIQUE INDEX uq_sys_terms_policy_import_source ON public.sys_terms_policy_import_history USING btree (tenant_id, branch_id, source_system, source_terms_id)`

### `sys_user`

- PK/UNIQUE: `pk_sys_user` PRIMARY KEY (tenant_id, branch_id, user_seq); `uq_sys_user_email` UNIQUE (tenant_id, branch_id, email); `uq_sys_user_user_id` UNIQUE (tenant_id, branch_id, user_id)
- FK: `fk_sys_user_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id)
- 인덱스: `CREATE INDEX idx_sys_user_status ON public.sys_user USING btree (tenant_id, branch_id, status)`; `CREATE UNIQUE INDEX pk_sys_user ON public.sys_user USING btree (tenant_id, branch_id, user_seq)`; `CREATE UNIQUE INDEX uq_sys_user_email ON public.sys_user USING btree (tenant_id, branch_id, email)`; `CREATE UNIQUE INDEX uq_sys_user_user_id ON public.sys_user USING btree (tenant_id, branch_id, user_id)`

### `sys_user_import_history`

- PK/UNIQUE: `pk_sys_user_import_history` PRIMARY KEY (tenant_id, branch_id, user_seq); `uq_sys_user_import_history_source` UNIQUE (source_system, source_user_seq)
- FK: `fk_sys_user_import_history_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_user_import_history_user` FOREIGN KEY (tenant_id, branch_id, user_seq) REFERENCES sys_user(tenant_id, branch_id, user_seq)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_user_import_history ON public.sys_user_import_history USING btree (tenant_id, branch_id, user_seq)`; `CREATE UNIQUE INDEX uq_sys_user_import_history_source ON public.sys_user_import_history USING btree (source_system, source_user_seq)`

### `sys_user_role`

- PK/UNIQUE: `sys_user_role_pkey` PRIMARY KEY (user_id, role_id)
- FK: `fk_sys_user_role_role` FOREIGN KEY (role_id) REFERENCES sys_role(role_id) ON DELETE CASCADE
- 인덱스: `CREATE INDEX ix_sys_user_role_role ON public.sys_user_role USING btree (role_id, is_active)`; `CREATE UNIQUE INDEX sys_user_role_pkey ON public.sys_user_role USING btree (user_id, role_id)`

### `sys_user_role_assignment`

- PK/UNIQUE: `pk_sys_user_role_assignment` PRIMARY KEY (tenant_id, branch_id, user_seq, role_id)
- FK: `fk_sys_user_role_assignment_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_user_role_assignment_role` FOREIGN KEY (tenant_id, branch_id, role_id) REFERENCES sys_role_definition(tenant_id, branch_id, role_id); `fk_sys_user_role_assignment_user` FOREIGN KEY (tenant_id, branch_id, user_seq) REFERENCES sys_user(tenant_id, branch_id, user_seq)
- 인덱스: `CREATE INDEX idx_sys_user_role_assignment_role ON public.sys_user_role_assignment USING btree (tenant_id, branch_id, role_id)`; `CREATE UNIQUE INDEX pk_sys_user_role_assignment ON public.sys_user_role_assignment USING btree (tenant_id, branch_id, user_seq, role_id)`

### `sys_user_terms_consent`

- PK/UNIQUE: `pk_sys_user_terms_consent` PRIMARY KEY (tenant_id, branch_id, consent_id)
- FK: `fk_sys_user_terms_consent_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_user_terms_consent_policy` FOREIGN KEY (tenant_id, branch_id, terms_type, terms_version) REFERENCES sys_terms_policy(tenant_id, branch_id, terms_type, terms_version); `fk_sys_user_terms_consent_user` FOREIGN KEY (tenant_id, branch_id, user_seq) REFERENCES sys_user(tenant_id, branch_id, user_seq)
- 인덱스: `CREATE INDEX idx_sys_user_terms_consent_policy ON public.sys_user_terms_consent USING btree (tenant_id, branch_id, terms_type, terms_version)`; `CREATE INDEX idx_sys_user_terms_consent_user ON public.sys_user_terms_consent USING btree (tenant_id, branch_id, user_seq, agreed_at DESC)`; `CREATE UNIQUE INDEX pk_sys_user_terms_consent ON public.sys_user_terms_consent USING btree (tenant_id, branch_id, consent_id)`

### `sys_user_terms_consent_import_history`

- PK/UNIQUE: `pk_sys_user_terms_consent_import_history` PRIMARY KEY (tenant_id, branch_id, consent_id); `uq_sys_user_terms_consent_import_source` UNIQUE (source_system, source_consent_id)
- FK: `fk_sys_user_terms_consent_import_branch` FOREIGN KEY (tenant_id, branch_id) REFERENCES sys_branch(tenant_id, branch_id); `fk_sys_user_terms_consent_import_consent` FOREIGN KEY (tenant_id, branch_id, consent_id) REFERENCES sys_user_terms_consent(tenant_id, branch_id, consent_id)
- 인덱스: `CREATE UNIQUE INDEX pk_sys_user_terms_consent_import_history ON public.sys_user_terms_consent_import_history USING btree (tenant_id, branch_id, consent_id)`; `CREATE UNIQUE INDEX uq_sys_user_terms_consent_import_source ON public.sys_user_terms_consent_import_history USING btree (source_system, source_consent_id)`

### `terms_policy`

- PK/UNIQUE: `terms_policy_pkey` PRIMARY KEY (terms_id); `uq_terms_policy_type_version` UNIQUE (terms_type, terms_version)
- FK: 없음
- 인덱스: `CREATE INDEX idx_terms_policy_active ON public.terms_policy USING btree (terms_type, is_active)`; `CREATE INDEX idx_terms_policy_effective ON public.terms_policy USING btree (effective_from, effective_to)`; `CREATE INDEX idx_terms_policy_type_active ON public.terms_policy USING btree (terms_type, is_active)`; `CREATE UNIQUE INDEX terms_policy_pkey ON public.terms_policy USING btree (terms_id)`; `CREATE UNIQUE INDEX uq_terms_policy_type_version ON public.terms_policy USING btree (terms_type, terms_version)`
- 타입/NULL 차이: `created_by`: `character varying(50)`, NULL (기준: `character varying(100)`, NOT NULL); `created_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NOT NULL); `updated_by`: `character varying(50)`, NULL (기준: `character varying(100)`, NULL); `updated_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NULL)

### `user_terms_consent`

- PK/UNIQUE: `user_terms_consent_pkey` PRIMARY KEY (consent_id)
- FK: `fk_user_terms_consent_user` FOREIGN KEY (user_seq) REFERENCES users(user_seq)
- 인덱스: `CREATE INDEX idx_user_terms_consent_source ON public.user_terms_consent USING btree (consent_source, agreed_at DESC)`; `CREATE INDEX idx_user_terms_consent_terms ON public.user_terms_consent USING btree (terms_type, terms_version)`; `CREATE INDEX idx_user_terms_consent_user ON public.user_terms_consent USING btree (user_seq, agreed_at DESC)`; `CREATE INDEX idx_user_terms_consent_user_time ON public.user_terms_consent USING btree (user_seq, agreed_at DESC)`; `CREATE UNIQUE INDEX user_terms_consent_pkey ON public.user_terms_consent USING btree (consent_id)`
- 타입/NULL 차이: `created_at`: `timestamp without time zone`, NOT NULL (기준: `timestamp with time zone`, NOT NULL)

### `users`

- PK/UNIQUE: `users_email_key` UNIQUE (email); `users_pkey` PRIMARY KEY (user_seq); `users_user_id_key` UNIQUE (user_id)
- FK: 없음
- 인덱스: `CREATE INDEX idx_users_email ON public.users USING btree (email)`; `CREATE INDEX idx_users_status ON public.users USING btree (status)`; `CREATE INDEX idx_users_user_id ON public.users USING btree (user_id)`; `CREATE UNIQUE INDEX users_email_key ON public.users USING btree (email)`; `CREATE UNIQUE INDEX users_pkey ON public.users USING btree (user_seq)`; `CREATE UNIQUE INDEX users_user_id_key ON public.users USING btree (user_id)`
