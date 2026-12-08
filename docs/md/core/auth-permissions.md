# 기관·사업장별 프로그램 권한

## 적용 범위와 현재 상태

2026-12-09 소스 기준이다. 로그인·회원가입·복구·세션·서비스 접근 플래그 계약은 유지한다. 권한 기반과 관리 API만 개편했으며 관리 메뉴·화면은 만들지 않았다. 운영 DB에 이 DDL이나 seed를 자동 적용하지 않는다.

- 기존 `common/auth/PermissionController → PermissionService → PermissionMapper → PermissionMapper.xml`을 단일 경로로 사용한다. 별도 `ScopedPermissionMapper` Java/XML과 중복 테스트는 통합했다.
- 인증된 작업자·사업장은 pastor와 같은 `RequestContextService`로 확인한다. 클라이언트가 보낸 `tenantId`, `branchId`, 역할 목록, 버튼 상태를 신뢰하지 않는다.
- pastor는 `PROGRAM_PASTOR`를 DB·화면·API 검사에 동일하게 사용한다. `/about/pastor`는 URL이며 소스 파일 경로는 권한 키가 아니다. 첨부의 기존 `pgmId=pastor`는 파일 분류 키이므로 변경하지 않는다.
- 공개 pastor 조회는 기존대로 비로그인에게 허용한다. 등록·수정·삭제와 pastor 공통 첨부 업로드·단건 삭제에는 서버 권한 검사를 연결했다. **다른 업무 API 전체가 이 액션 검사로 전환된 것은 아니다.** 각 비공개 조회·내보내기·업무 변경 경계에 `requirePermission`을 연결해야 한다.
- 연혁·예배시간과 요청된 공식 게시판·행사달력은 아래의 화면별 프로그램 ID로 버튼을 판단한다. 이 중 pastor 외 업무 API에는 아직 이 액션을 서버에서 강제하지 않으므로 버튼 숨김을 API 인가로 간주하지 않는다. 기존 서비스 접근 플래그도 별도로 필요하며 역할 부여가 서비스 플래그를 자동 변경하지 않는다.

### 공식 화면 프로그램과 예시 권한

| 화면 | 프로그램 ID | 예시 CRUD 역할 |
|---|---|---|
| 목회자 소개 | `PROGRAM_PASTOR` | `R_ADM_001` |
| 예배시간 | `PROGRAM_WORSHIP_TIME` | `R_ADM_001` |
| 연혁 | `PROGRAM_HISTORY` | `R_ADM_001`, `R_GEN_001` |
| 설교 | `PROGRAM_SERMONS` | `R_ADM_001`, `R_GEN_001` |
| 주일학교 / 청년부 | `PROGRAM_SCHOOL` / `PROGRAM_YOUTH` | `R_ADM_001`, `R_GEN_001` |
| 공지 / 주보 / 앨범 | `PROGRAM_NOTICE` / `PROGRAM_BULLETIN` / `PROGRAM_GALLERY` | `R_ADM_001`, `R_GEN_001` |
| 행사달력 / 선교 | `PROGRAM_EVENTCALENDAR` / `PROGRAM_MISSION` | `R_ADM_001`, `R_GEN_001` |
| 성도소식 / 배너 | `PROGRAM_MEMBER` / `PROGRAM_BANNER` | `R_ADM_001`, `R_GEN_001` |

빈 DB 예시 seed는 위 역할에 READ·CREATE·UPDATE·DELETE를 부여하고, `(1,1)`의 `admin`과 `person_000028`을 각각 `R_ADM_001`, `R_GEN_001`에 연결한다. 인사 seed로 생성한 `person_000028` 계정은 비활성이며 이 연결만으로 활성화되지 않는다. 운영 반영 전 해당 계정의 실제 사용자를 확인한다. 권한은 다른 역할 및 직접 허용과 OR로 합산되며, 위 예시 이외의 기존 허용은 자동 회수하지 않는다.

## 권한 판정

```text
유효한 같은 기관·사업장 계정
AND 활성 사업장
AND 활성·미삭제 역할/사용자 역할 연결 (역할 허용에 해당)
AND 활성·미삭제 프로그램 + open_status_code = ACTIVE
AND 활성·미삭제 프로그램 액션
AND (어느 역할에서든 허용 OR 사용자 직접 허용)
```

- 없는 행, `is_allowed=false`, 비활성·삭제 상태는 미부여다. 명시적 거부나 역할 간 우선순위는 없다.
- 상위 역할의 업무 액션은 하위 역할에 상속하지 않는다.
- 중앙 권한관리자도 프로그램 액션을 우회하지 않는다. 업무 액션은 명시적으로 부여한다.
- `READ`, `CREATE`, `UPDATE`, `DELETE`, `EXPORT_EXCEL`, `EXPORT_PDF`를 기본 액션 코드로 사용한다. 그 밖의 기능은 대문자 액션 **행**으로 확장하며 PDF 등의 컬럼을 추가하지 않는다.
- 내보내기 허용을 `READ`만으로 대신하지 않는다. 실제 내보내기 API에서 정확한 액션과 데이터 범위를 검사해야 한다.
- 사용자 직접 허용을 회수해도 다른 역할에서 허용했다면 유효 권한은 유지된다. 전체 회수 시 역할과 직접 허용 양쪽을 확인한다.
- 직접 허용은 이번 버전에서 자동 만료하지 않는다. 중앙관리자가 사유를 기록해 부여·회수한다.
- 액션 지원을 끄면 기존 부여 행이 있어도 즉시 거부한다. 다시 켜면 보존된 허용이 유효해지므로 재활성화 전 연결된 역할·직접 허용을 검토한다.

프론트 `useAuthPermission`은 화면 진입·경로 변경·인증 revision 변경 시 서버를 다시 조회한다. 로그인 응답이나 sessionStorage의 권한은 버튼 판단의 정본이 아니다. 조회 중·오류·이전 계정의 늦은 응답은 허용하지 않으며 오류와 재시도를 제공한다. 화면을 계속 열어 둔 동안의 변경은 다음 진입/수동 재조회에 표시되지만, 서버 검사는 업무 요청마다 최신 DB를 조회하므로 회수된 권한으로 저장할 수 없다.

버튼은 공통 `data-action="CREATE"` 등의 식별자를 쓴다. 페이지의 등록/수정 상태에 따라 정확한 액션을 선택한다. `cancel`은 로컬 편집 취소로 권한 액션이 아니다. 기존 화면의 `edit/save/delete` 명령은 호환 어댑터만 남겼으며 신규 화면은 정확한 대문자 액션을 사용한다.

pastor 등록 SQL은 삭제된 프로필에만 허용한다. 이미 조회되는 프로필은 수정 API를 사용해야 하며 `CREATE`만으로 기존 내용을 덮어쓸 수 없다. 프로필 삭제는 기관·사업장 자체를 삭제하지 않는다.

## 테이블과 표준 용어

모든 PK/FK/조회·변경은 `(tenant_id bigint, branch_id bigint)`를 포함한다. 신규 테이블은 범위 두 컬럼을 선두, 삭제 세 컬럼과 감사 여섯 컬럼을 후미에 둔다. 기준은 [컬럼 표준](column-standard.md)과 [명명 기준](table-naming-standard.md)이다.

| 테이블 | 한 행의 의미 |
|---|---|
| [sys_program](../../table/sys_program.sql) | 프로그램 정의와 실제 URL |
| [sys_role](../../table/sys_role.sql) | 역할 정의·표시 계층·중앙관리·직계 하위 역할 부여 위임 |
| [sys_user_role](../../table/sys_user_role.sql) | 같은 사업장 sys_user와 역할의 연결 |
| [sys_program_action](../../table/sys_program_action.sql) | 프로그램이 지원하는 액션과 지원 여부 |
| [sys_role_program_action](../../table/sys_role_program_action.sql) | 역할의 프로그램 액션 허용 |
| [sys_user_program_action](../../table/sys_user_program_action.sql) | 특정 사용자의 직접 액션 허용 |
| [sys_permission_history](../../table/sys_permission_history.sql) | 변경 전후 행·사유·인증 작업자·시각 |

| 컬럼 | 타입/의미 |
|---|---|
| `program_id` | `varchar(50)`, DB·화면·API 공통 식별자 |
| `role_id`, `parent_role_id` | `varchar(30)`, 역할 및 같은 사업장의 논리 상위 역할 |
| `action_code` | `varchar(40)`, `^[A-Z][A-Z0-9_]*$` |
| `action_name` | `varchar(100)`, 액션 표시 이름 |
| `is_permission_admin` | `boolean`, 중앙 권한관리 허용; 역할 ID 문자열과 독립 |
| `can_assign_children` | `boolean`, 직계 하위 비관리자 역할 신규 부여 허용 |
| `is_allowed` | `boolean`, 허용 여부; false는 차단이 아님 |
| `user_seq` | `bigint`, 사용자 직접 허용에서 sys_user의 안정적인 내부 계정 번호 |
| `history_id` | `bigint identity`, 사업장별 PK에 포함되는 이력 식별자 |
| `resource_type`, `resource_key` | `varchar(30)`, `varchar(300)`, 변경 구분과 대상 조합 |
| `before_data`, `after_data` | `jsonb`, 권한 행 스냅샷; 신규의 변경 전 값은 NULL |
| `reason` | `varchar(500)`, 필수 변경 사유 |

기존 세 테이블의 `reg_*`/`upd_*` 및 생성형 표준 감사 컬럼은 기존 소비자 호환을 위해 유지한다. 신규 테이블에는 이 중복 컬럼을 만들지 않는다. 기존 `sys_user_role.user_id`는 sys_user와 같은 `varchar(20)`으로 맞추고 같은 사업장 사용자 FK를 추가했다. 로그인 ID 변경을 도입한다면 이 연결도 별도 이관해야 하며, 단순히 sys_user의 ID만 수정하지 않는다.

상위 역할은 자기참조 FK를 만들지 않는다. 관리 서비스가 같은 사업장 내 존재 여부와 순환을 검사한다. 직접 업무 연결 FK는 범위를 포함한다.

## 중앙관리와 위임

중앙관리자는 활성 보유 역할 중 `is_permission_admin=true`가 있는 사용자다. `R_ADM_001`, `R_SYSTEM` 등 이름 자체에는 특별 권한이 없다. 초기 중앙관리자 지정은 확인된 사용자에게 승인된 DB 초기화/이관 절차로 수행한다.

일반 담당자의 역할 부여는 다음 조건을 모두 만족해야 한다.

1. 같은 기관·사업장의 활성 사용자에게 부여한다.
2. 담당자가 직접 보유한 활성 역할에 `can_assign_children=true`가 명시되어 있다.
3. 대상 역할이 그 역할의 **직계 하위**이며 활성·미삭제 상태다.
4. 대상 역할은 중앙관리자 역할이 아니다.
5. 자기 자신에게 부여하지 않는다.
6. 해당 사용자-역할 연결이 아직 존재하지 않는다. 비활성 연결 재활성화도 중앙관리자의 변경으로 취급한다.

역할 정의·계층·위임 설정·프로그램 지원 액션·역할별 액션·직접 허용·기존 역할 연결 수정 및 회수는 모두 중앙관리자만 가능하다. 회수는 `active=false` 또는 `allowed=false`, 정의의 중지는 `active=false`로 수행하며 물리 삭제 API는 제공하지 않는다.

권한 변경은 사업장 `com_corp` 행 잠금 → 작업자 재확인 → 인가·대상 확인 → 변경 → 마지막 중앙관리자 보존 확인 → 전후 이력 저장을 하나의 트랜잭션으로 처리한다. 실패하면 전체 롤백한다. 이 보호는 권한 관리 API의 변경에 적용되며, 외부 계정 관리·잠금·직접 DB 수정으로 인한 관리자 접근 상실까지 자동 방지하는 것은 아니다.

이력은 사용자 비밀번호·세션을 포함하지 않는다. 작업자는 클라이언트 입력이 아닌 `user:<user_seq>`다. IP는 현재 수집하지 않아 NULL이며 전달 헤더를 추정 저장하지 않는다. 이력 API는 중앙관리자만 접근하고 커서·최대 100행으로 조회한다. 앱 계정 `church_app`에는 이력 SELECT/INSERT만 허용한다. DB 소유자·관리자에 의한 훼손 방지는 별도 DB 감사·백업 통제가 필요하다.

## 관리 API

기본 경로: `/api/auth/permissions`. 기존 세션·사업장 검증과 변경 요청 CSRF 보호를 유지한다. `/api/auth/**`가 공개 경로에 포함되어 있어도 아래 서비스는 자체 인증·인가를 생략하지 않는다.

| 방식/경로 | 동작 |
|---|---|
| `GET /programs/{programId}` | 현재 사용자 유효 권한, 없는 허용은 `actions: []` |
| `GET /catalog/{kind}` | 중앙관리자 정의·연결 조회 |
| `GET /assignable-roles` | 담당자에게 위임된 직계 하위 역할 조회 |
| `GET /history?beforeId=…&limit=50` | 중앙관리자 변경 이력 |
| `PUT /programs/{programId}` | 프로그램 생성/수정 |
| `PUT /roles/{roleId}` | 역할 생성/수정 |
| `PUT /programs/{programId}/actions/{actionCode}` | 지원 액션 생성/수정 |
| `PUT /roles/{roleId}/programs/{programId}/actions/{actionCode}` | 역할 액션 허용/회수 |
| `PUT /users/{userId}/programs/{programId}/actions/{actionCode}` | 사용자 직접 허용/회수 |
| `PUT /users/{userId}/roles/{roleId}` | 사용자 역할 연결 부여/수정/회수 |

`kind`: `program`, `role`, `program-action`, `role-action`, `user-action`, `user-role`.
생성/수정은 PUT upsert이며 삭제된 행을 암묵 복구하지 않는다. 정렬 기본값은 0이고, Boolean 필드는 반드시 명시한다.

요청 DTO의 필드:

```json
{
  "program": {"programName":"목회자 소개","categoryCode":"010001","routePath":"/about/pastor","sortOrder":1,"active":true,"description":null,"reason":"프로그램 등록"},
  "role": {"roleName":"총무담당자","parentRoleId":null,"sortOrder":10,"active":true,"permissionAdmin":false,"assignChildren":true,"description":null,"reason":"역할 등록"},
  "programAction": {"actionName":"PDF","active":true,"reason":"검증된 PDF API 도입"},
  "roleOrUserAction": {"allowed":false,"reason":"담당 업무 변경"},
  "userRole": {"active":true,"reason":"신규 담당자 발령"}
}
```

위 객체들은 각 API 요청 본문의 예시를 한 곳에 모은 것이며, 실제 요청에서는 해당 내부 객체만 보낸다. 역할의 프로그램 전체를 제거하려면 해당 프로그램의 모든 역할 액션을 회수한다. 다른 역할·직접 허용이 남아 있으면 사용자는 계속 접근할 수 있다. PDF 액션 등록만으로 PDF 기능이 구현되거나 API가 보호되지는 않는다.

## 빈 DB seed와 기존 DB 배포

[create_all.sql](../../table/create_all.sql)과 [load_all.sql](../../table_seed/load_all.sql)은 빈 DB 초기 생성용이다. 샘플은 `(1,1)`에서만 중앙관리자·일반·총무·차량 역할과 위 공식 프로그램을 준비하고, 위에 명시된 두 계정에 역할을 연결한다. 엑셀·PDF는 미구현이므로 지원을 끈다. 새 사용자를 임의로 활성화하거나 운영 계정에 권한을 일괄 부여하지 않는다.

기존 운영 DB에는 seed를 실행하지 않는다. 배포 전 별도 복제 검증 DB에서 다음을 완료한다.

1. 실제 PK·범위·컬럼·사용자 연결·데이터·뷰/트리거/FK/외부 배치를 조사하고 복원 가능한 백업을 확보한다.
2. `sys_role`의 새 세 컬럼과 자기부모 CHECK, 사용자 연결의 길이·FK 전제조건을 확인한다. 범위가 없는 구형 DB는 이 소스의 직접 업그레이드 대상으로 간주하지 않는다.
3. 신규 액션·허용·이력 네 테이블을 생성하고 앱 이력 변경 권한을 제한한다.
4. 검증한 범위별 프로그램 지원 액션을 명시적으로 등록한다. 기존 권한의 true만으로 프로그램 지원 여부를 추정하지 않는다.
5. 기존 `can_read/can_write/can_update/can_delete`를 각각 READ/CREATE/UPDATE/DELETE로 이관한다. `is_open`, 삭제·활성 상태와 프로그램 공개 상태를 확인해 잠겨 있던 권한이 열리지 않게 한다. 기존 역할 ID를 자동 변경하지 않는다.
6. 별도 definition/assignment 체계에 데이터가 있다면 기존 체계와 차이를 검토한다. 자동 UNION으로 합치면 권한이 확대될 수 있으므로 승인된 결과만 이관한다. 누락된 사용자·등록자를 추정 생성하지 않는다.
7. 확인된 중앙관리자·위임 역할·상위 관계를 명시적으로 설정하고 기존 사용자별 유효 권한과 비교한다. 감사 출처가 없는 값을 임의로 만들지 않는다.
8. 앱 쓰기를 중지하고 DB와 앱/프론트를 함께 배포한다. 신규 테이블이 없으면 실패하며 구 테이블로 조용히 폴백하지 않는다.
9. 사업장 교차 접근, OR 합산, 회수, 미지원 액션, 직계 부여, 자기부여·중앙역할 부여 차단, 기존 연결 수정 차단, 이력 롤백을 확인한다.
10. rollback 가능 상태로 원본을 보존한다. 이 문서는 미확인 운영 DB에 실행할 자동 이관 SQL이 아니다.

### 최종 삭제 검토 대상

다음은 **현재 런타임과 빈 DB 생성 경로에서 제외된 테이블**이다. 현재 운영 DB에서 즉시 삭제해도 된다는 뜻이 아니다. 작업 트리에서 제거된 구 DDL과 seed는 Git 이력에서 이전 버전을 참고한다.

| 테이블 | 대체 경로 |
|---|---|
| `sys_role_program_permission` | `sys_program_action` + `sys_role_program_action` |
| `sys_program_role_permission` | `sys_role_program_action` |
| `sys_user_role_assignment` | `sys_user_role` |
| `sys_role_definition` | `sys_role` |
| `sys_program_definition` | `sys_program` |

삭제 승인 조건: 전 범위 이관·유효 권한 대조 완료, 복원 검증, 실제 DB FK/뷰/트리거/함수/외부 배치 참조 없음, 배포본의 구 SQL 참조 없음, 보존 정책·rollback 기간 충족. 확인 후 자식 연결 테이블부터 제거하며 `CASCADE`로 숨은 의존성을 강제 삭제하지 않는다. `sys_role`, `sys_program`, `sys_user_role`, `sys_user`는 유지 대상이다.

2026-12-09 로컬 DEV 확인: 위 다섯 구 테이블이 현재 없다. 이전 점검에서는 `sys_role_program_permission`에 역할과 연결되지 않은 12행이 있었으므로, 삭제 시점·백업·복원 및 이관 여부를 확인하기 전에는 해당 데이터의 이관 완료로 판단하지 않는다. 공식 화면 권한 추가 트랜잭션은 구 테이블을 삭제하지 않았다.

## 검증

루트:

```powershell
.\gradlew.bat test --tests "com.main.app.common.auth.*" --tests "com.main.app.common.config.ScopedSessionAuthenticationFilterTest" --tests "com.main.app.common.attachment.*" --tests "com.main.app.official.about.pastor.*"
Set-Location frontend
node --test --test-concurrency=1 tests\auth-session.test.mjs tests\pastor.ui.test.mjs tests\worship-time.ui.test.mjs tests\history-identifiers.test.mjs
npm.cmd run build
```

`PermissionMapperDatabaseTest`와 `AccountMapperDatabaseTest` 등의 실제 PostgreSQL 테스트는 폐기 가능한 빈 DB에 `TENANT_TEST_JDBC_URL`, `TENANT_TEST_DB_USER`, `TENANT_TEST_DB_PASSWORD`를 설정해야 실행한다. 필수 DB owner 역할도 준비한다. 미설정으로 skip된 DB 테스트를 SQL 실행 검증 완료로 간주하지 않는다. 새 DB bootstrap/seed의 전체 검증은 [빈 DB 생성 가이드](../../table/README.md)와 `src/test/resources/sql/bootstrap_create_test.sql`을 따른다.

### 이전 권한 기반 작업의 검증 결과

2026-12-09 로컬 검증: 위 Java 범위는 총 123개 중 114개 통과, 실제 DB 설정을 요구하는 9개는 skip했다. 프론트 auth/session 11개, pastor 22개, 예배시간 6개, 연혁 4개가 통과했으며 TypeScript·Vite 프로덕션 빌드도 성공했다. bootstrap이 실제 포함하는 CREATE TABLE 48개와 이 문서의 상대 링크를 확인했다.

**미완료:** 검증 DB 환경변수가 없고 Docker 엔진이 실행 중이 아니어서 PostgreSQL에서 신규 DDL·권한 SQL·seed를 실행하지 못했다. 운영 DB 변경·이관·삭제도 수행하지 않았다. 이 결과만으로 운영 배포나 위 다섯 구 테이블의 삭제를 승인하지 않는다.

### 공식 화면 권한 작업

2026-12-09 로컬 DEV `(1,1)`에서 공식 프로그램 13개와 CRUD 지원·역할별 허용, 요청된 사용자 역할 연결을 트랜잭션으로 추가하고 변경 이력을 기록했다. 두 요청 계정의 유효 권한 13개와 두 계정 및 비로그인 화면의 버튼 표시를 확인했다. 이는 구 권한 데이터 전체의 이관 검증이나 pastor 외 업무 API의 서버 인가 검증을 뜻하지 않는다.
