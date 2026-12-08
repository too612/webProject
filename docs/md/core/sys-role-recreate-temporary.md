# sys_role DROP·재생성 임시 작업 안내

작업 완료 후 삭제할 임시 문서다. 사용자가 2026-12-09 제공한 참조 FK 조회 결과 두 건을 기준으로 하며, DB에 실행된 스크립트가 아니다.

## 대상과 주의사항

- 삭제·재생성 대상은 `public.sys_role` 하나다. 다른 테이블의 데이터는 삭제하지 않는다.
- `sys_role`의 **모든 기관·사업장 역할 데이터가 삭제**된다. 실행 전에 역할·사용자 연결·역할별 프로그램 권한 데이터와 DDL·권한을 복원 가능한 형태로 백업한다.
- 앱의 로그인·권한 변경 등 관련 요청을 중지하고, 유지보수 시간에 DB 소유자 또는 적절한 권한의 계정으로 실행한다.
- 전체 절차는 **같은 DB 연결·하나의 트랜잭션**에서 진행한다. 중간에 커밋하거나 연결을 바꾸지 않는다. 트랜잭션은 완료 또는 롤백 전까지 관련 테이블 접근을 막을 수 있다.
- 예상하지 못한 의존성·오류가 발생하면 중단하고 `ROLLBACK;`을 실행한다. `DROP TABLE ... CASCADE`로 우회하지 않는다.

## 1. 참조 FK 확인

```sql
SELECT current_database(), current_user;

SELECT conrelid::regclass AS referencing_table,
       conname AS constraint_name,
       pg_get_constraintdef(oid) AS constraint_definition
FROM pg_constraint
WHERE contype = 'f'
  AND confrelid = 'public.sys_role'::regclass;
```

확인된 FK:

| 참조 테이블 | FK 이름 | 기존 삭제 동작 |
|---|---|---|
| `sys_role_program_permission` | `fk_sys_role_program_permission_role` | `ON DELETE CASCADE` |
| `sys_user_role` | `fk_sys_user_role_role` | `ON DELETE CASCADE` |

위 두 건과 실제 결과가 다르면 아래 스크립트를 그대로 실행하지 말고 추가 의존성을 먼저 확인한다.

## 2. FK 해제·DROP

```sql
BEGIN;

ALTER TABLE public.sys_role_program_permission
    DROP CONSTRAINT fk_sys_role_program_permission_role;

ALTER TABLE public.sys_user_role
    DROP CONSTRAINT fk_sys_user_role_role;

DROP TABLE public.sys_role RESTRICT;
```

**아직 COMMIT하지 않는다.**

## 3. 테이블 재생성·역할 데이터 복원

같은 DB 연결에서 다음을 진행한다.

1. [sys_role.sql](../../table/sys_role.sql) 전체를 실행한다. 이 파일은 새 테이블 정의이므로 기존 테이블의 인덱스·주석·소유자도 함께 생성한다.
2. 백업한 역할 데이터를 새 구조에 맞춰 복원한다. 생성형 `created_*`, `updated_*` 컬럼에는 직접 INSERT하지 않고 원본 `reg_*`, `upd_*` 컬럼을 사용한다.
3. 기존 사용자 연결과 구 역할별 프로그램 권한이 참조하는 `(tenant_id, branch_id, role_id)`가 모두 존재하도록 한다.
4. 새 `is_permission_admin`, `can_assign_children`의 기본값은 false다. 확인된 중앙관리자 역할과 위임 대상만 명시적으로 설정한다. 상위 관계는 자동 상속을 의미하지 않는다.

[역할 seed](../../table_seed/sys_role_seed.sql)는 `(1,1)`의 예시 역할 네 개만 포함한다. 기존 역할 ID를 자동 대체하는 이관 SQL이 아니다. 기존 역할을 복원한 뒤 그대로 실행하면 중복될 수 있고, seed만 실행하면 기존 연결이 참조하는 역할이 누락될 수 있다.

새 역할 ID를 사용하려면 참조 테이블의 연결을 승인된 대응표로 함께 이관해야 한다. 이 문서는 기존 연결 데이터의 삭제나 일괄 역할 변경을 수행하지 않는다.

## 4. 연결 누락 확인

아래 결과가 **0행**이어야 한다.

```sql
SELECT 'sys_user_role' AS source_table,
       ur.tenant_id, ur.branch_id, ur.role_id
FROM public.sys_user_role ur
WHERE NOT EXISTS (
    SELECT 1
    FROM public.sys_role r
    WHERE r.tenant_id = ur.tenant_id
      AND r.branch_id = ur.branch_id
      AND r.role_id = ur.role_id
)
UNION ALL
SELECT 'sys_role_program_permission' AS source_table,
       rp.tenant_id, rp.branch_id, rp.role_id
FROM public.sys_role_program_permission rp
WHERE NOT EXISTS (
    SELECT 1
    FROM public.sys_role r
    WHERE r.tenant_id = rp.tenant_id
      AND r.branch_id = rp.branch_id
      AND r.role_id = rp.role_id
);
```

결과가 있으면 역할 복원·연결 이관을 먼저 완료하거나 `ROLLBACK;`한다. 소프트 삭제된 연결도 FK 검사 대상이므로 제외하지 않는다.

## 5. FK·앱 접근 권한 복구

```sql
ALTER TABLE public.sys_user_role
    ADD CONSTRAINT fk_sys_user_role_role
    FOREIGN KEY (tenant_id, branch_id, role_id)
    REFERENCES public.sys_role (tenant_id, branch_id, role_id);

ALTER TABLE public.sys_role_program_permission
    ADD CONSTRAINT fk_sys_role_program_permission_role
    FOREIGN KEY (tenant_id, branch_id, role_id)
    REFERENCES public.sys_role (tenant_id, branch_id, role_id)
    ON DELETE CASCADE;

GRANT SELECT, INSERT, UPDATE, DELETE
    ON public.sys_role TO church_app;
```

`sys_user_role`은 새 설계대로 `ON DELETE CASCADE`를 제거한다. 구 `sys_role_program_permission`은 보존하는 동안 기존 FK 동작을 유지한다. 구 테이블을 삭제해도 된다는 의미는 아니다.

위 GRANT는 저장소의 앱 역할 `church_app` 기준이다. 백업한 별도 계정의 접근 권한·트리거·정책 등이 있다면 승인된 항목도 복구하고 확인한다.

## 6. 최종 확인·커밋

```sql
SELECT tenant_id, branch_id, role_id, role_name,
       parent_role_id, is_permission_admin, can_assign_children
FROM public.sys_role
ORDER BY tenant_id, branch_id, sort_order, role_id;

SELECT conrelid::regclass AS referencing_table,
       conname AS constraint_name,
       pg_get_constraintdef(oid) AS constraint_definition
FROM pg_constraint
WHERE contype = 'f'
  AND confrelid = 'public.sys_role'::regclass;
```

백업과의 역할 데이터 대조, 중앙관리자 설정, 참조 FK·접근 권한 복구를 확인한 경우에만 실행한다.

```sql
COMMIT;
```

중간에 문제가 발생하면 COMMIT 대신 같은 연결에서 실행한다.

```sql
ROLLBACK;
```

## 이 작업만으로 로그인 오류가 해결되지는 않음

이번에 확인한 로그인 오류는 `sys_role_program_action`이 존재하지 않아 발생했다. `sys_role` 재생성만으로 해결됐다고 판단하지 않는다.

신규 액션·허용·이력 테이블 네 개, `sys_user_role`의 나머지 구조 변경, 기존 권한 데이터 이관·앱 접근 권한 설정은 별도로 필요하다. [권한 기반 정본](auth-permissions.md)의 이관 절차에 따라 관련 작업을 완료한 뒤 앱을 재개하고 로그인·사업장 격리·권한 판정을 검증한다. 기존 DB에 빈 DB용 `create_all.sql` / `load_all.sql`을 실행하지 않는다.


sys_role_program_permission
sys_program_role_permission
sys_user_role_assignment
sys_role_definition
sys_program_definition