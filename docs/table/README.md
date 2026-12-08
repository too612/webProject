# PostgreSQL 빈 DB 초기 생성

새 PostgreSQL의 **빈 DB**에 저장소의 테이블과 단일 기관 기준 데이터를 생성하는 절차다. 운영 데이터의 백업·이관이나 기존 DB에 seed를 추가하는 절차가 아니다. 새 PostgreSQL 버전에서의 호환성은 별도 테스트한다.

상세 기준은 [단일 기관 기준 seed](../md/core/tenant-data-policy.md#저장소의-단일-기관-기준-seed)를 따른다.

권한은 [프로그램 액션 기반 단일 체계](../md/core/auth-permissions.md)를 생성한다. 구 definition/assignment 및 컬럼형 역할 권한 테이블은 신규 생성에서 제외한다. 기존 DB는 이관·검증 없이 seed를 실행하거나 구 테이블을 삭제하지 않는다.

## 1. 실행 환경 확인

저장소 루트의 PowerShell에서 실행한다. 아래 예시의 `localhost`, `5433`, `postgres`, `새DB이름`은 실제 새 서버와 계정에 맞게 바꾼다. 비밀번호는 명령에 넣지 않고 인증 프롬프트 등 환경에 맞는 방법으로 입력한다.

```powershell
psql --version
createdb --version
chcp 65001
$env:PGCLIENTENCODING = "UTF8"
```

명령을 찾을 수 없으면 사용할 PostgreSQL의 `bin` 디렉터리를 PATH에 추가하거나 실행 파일의 전체 경로를 사용한다. 접속 대상이 새 서버인지 확인한다.

```powershell
psql -X -h localhost -p 5433 -U postgres -d postgres
```

```sql
\conninfo
SELECT version(), current_user, current_database();
SELECT rolname, rolcanlogin, rolsuper, rolcreatedb, rolcreaterole
FROM pg_roles WHERE rolname IN ('church_owner', 'church_app');
\q
```

- DB 관리자가 소유 전용 `church_owner` (`NOLOGIN`)와 비관리자 앱 로그인 `church_app`을 준비한다. 이미 존재하면 속성과 권한을 확인하고 다시 생성하지 않는다.
- 실행 계정에는 DB 생성, `public` 스키마 생성, `pg_trgm`·`pgcrypto` 확장 생성, 테이블 소유자를 `church_owner`로 지정하고 `church_app`에 권한을 부여할 권한이 필요하다. 아래 예시는 필요한 권한이 있는 관리자 계정을 가정한다.
- DB별 `CONNECT` 권한, `PUBLIC` 기본 권한, 앱 인증과 다른 서비스 DB에 대한 접근 차단은 별도 구성·검증한다. 비밀번호를 명령이나 기록에 넣지 않는다.
- 적재할 seed의 내용, 관리자 계정, 도메인, 역할·약관과 원본 감사값을 미리 확인한다. 애플리케이션 쓰기, 스케줄러 및 ID 발급을 중지하고 캐시된 ID를 가진 기존 DB 세션도 종료한다.

## 2. 빈 DB 생성

```powershell
createdb -h localhost -p 5433 -U postgres -T template0 -E UTF8 새DB이름
$LASTEXITCODE
```

종료 코드가 `0`인지 확인한다. 기존 DB를 삭제하거나 덮어쓰지 않는다. 이미 준비된 빈 DB를 사용할 때는 이 단계를 건너뛰고 대상과 권한을 확인한다.

## 3. 테이블 생성

```powershell
psql -X -h localhost -p 5433 -U postgres -d 새DB이름 -f docs\table\create_all.sql
$LASTEXITCODE
```

`Target database name:`에 **연결한 DB 이름**을 입력한다. [create_all.sql](create_all.sql)은 확장과 테이블을 순서대로 생성하며 하나의 트랜잭션으로 처리한다. 종료 코드가 `0`이 아니면 오류를 해결하기 전까지 다음 단계로 진행하지 않는다.

## 4. 기준 데이터 적재

```powershell
psql -X -h localhost -p 5433 -U postgres -d 새DB이름 -f docs\table_seed\load_all.sql
$LASTEXITCODE
```

[load_all.sql](../table_seed/load_all.sql)의 프롬프트에 다음 값을 입력한다.

| 프롬프트 | 입력 |
|---|---|
| `Target database name` | 연결한 DB 이름 |
| `Verified source UTC offset in minutes` | 확인된 원본 시간대의 UTC 오프셋 분. 원본이 한국 표준시인 경우 `540` |
| `Verified scheduler history creator` | 확인된 스케줄러 이력의 실제 등록자 |
| `Verified consent creators JSON (keys 10, 11, 12)` | 동의 ID별 실제 등록자. 형식: `{"10":"등록자","11":"등록자","12":"등록자"}` |
| `Church hostname or IPv4 address (without port)` | 실제 요청의 소문자 호스트 또는 서버 IPv4. 프로토콜·포트 없이 입력 |

기관 호스트는 `church_domain` 변수로 미리 전달할 수도 있다. 실제 요청 호스트가 앱에 전달되는지 별도로 확인한다. 예시 등록자를 그대로 사용하지 않는다. 실제 등록자나 시간대 근거를 확인할 수 없다면 추정하여 실행하지 않는다. 입력 시 한글이 포함된다면 터미널도 UTF-8로 설정한다.

seed는 `(tenant_id, branch_id) = (1, 1)` 기준으로 적재하며 마지막에 대상 시퀀스를 조정한다. 종료 코드가 `0`이 아니면 이후 작업을 중지한다. **전체 seed는 하나의 트랜잭션이 아니므로** 실패 전에 일부 데이터가 남을 수 있다. 원인을 확인하고 별도의 빈 DB를 다시 준비한 뒤 처음부터 실행한다. 데이터가 들어 있는 DB에 무작정 재실행하지 않는다.

약관 동의 seed는 2027년 기준 약관을 참조하는 **새 샘플**이며 실제 동의 이관 자료가 아니다. 샘플 동의·등록 시각은 `2027-01-01 00:00:00`으로 맞춘다. 해당 약관의 효력 시작도 한국 시간 기준 2027년 1월 1일이므로 그 이전에 현재 유효한 운영 약관으로 간주하지 않는다. 운영 공개 전에는 실제 약관의 효력 범위와 사용자 동의 절차를 별도로 준비한다.

## 5. 생성 결과 확인

```powershell
psql -X -h localhost -p 5433 -U postgres -d 새DB이름
```

```sql
\conninfo
SELECT version(), current_database();
\dx
\dt public.*
SELECT count(*) AS code_count FROM public.com_code;
SELECT count(*) AS menu_count FROM public.sys_menu;
SELECT count(*) AS user_count FROM public.sys_user;
\q
```

대상 서버와 DB, 확장, 테이블 및 기준 데이터 건수를 확인한다. 애플리케이션 연결 후 로그인·메뉴·주요 기능을 테스트하고 새 버전 호환성을 검증한다. 기존 관리자 비밀번호 해시와 예시 도메인을 실제 환경에 그대로 사용하지 않으며, 설정과 스케줄러 작업을 확인하기 전에는 실행기를 가동하지 않는다.
