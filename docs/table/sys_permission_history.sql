CREATE TABLE public.sys_permission_history (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    history_id bigint GENERATED ALWAYS AS IDENTITY,
    resource_type varchar(30) NOT NULL,
    resource_key varchar(300) NOT NULL,
    before_data jsonb NULL,
    after_data jsonb NOT NULL,
    reason varchar(500) NOT NULL,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_sys_permission_history PRIMARY KEY (tenant_id, branch_id, history_id),
    CONSTRAINT ck_sys_permission_history_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_permission_history_reason CHECK (length(trim(reason)) > 0),
    CONSTRAINT ck_sys_permission_history_immutable CHECK (
        NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL
        AND updated_by IS NULL AND updated_at IS NULL AND updated_ip IS NULL
    )
);
COMMENT ON TABLE public.sys_permission_history IS '기관·사업장별 권한 변경 전후 감사 이력; 앱에는 SELECT·INSERT만 허용';
COMMENT ON COLUMN public.sys_permission_history.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_permission_history.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_permission_history.history_id IS '권한 변경 이력 번호';
COMMENT ON COLUMN public.sys_permission_history.resource_type IS 'program, role, program-action, role-action, user-action, user-role 구분';
COMMENT ON COLUMN public.sys_permission_history.resource_key IS '변경 대상 식별자 조합; 비밀값을 기록하지 않음';
COMMENT ON COLUMN public.sys_permission_history.before_data IS '변경 전 권한 행; 신규이면 NULL';
COMMENT ON COLUMN public.sys_permission_history.after_data IS '변경 후 권한 행; 사용자 비밀번호·세션은 포함하지 않음';
COMMENT ON COLUMN public.sys_permission_history.reason IS '권한 변경 사유';
COMMENT ON COLUMN public.sys_permission_history.is_deleted IS '공통 표준 컬럼; 감사 이력은 항상 false';
COMMENT ON COLUMN public.sys_permission_history.deleted_at IS '공통 표준 컬럼; 감사 이력은 항상 NULL';
COMMENT ON COLUMN public.sys_permission_history.deleted_by IS '공통 표준 컬럼; 감사 이력은 항상 NULL';
COMMENT ON COLUMN public.sys_permission_history.created_by IS '인증한 변경 작업자 user:내부계정번호 또는 승인된 시스템 작업자';
COMMENT ON COLUMN public.sys_permission_history.created_at IS '변경 시각';
COMMENT ON COLUMN public.sys_permission_history.created_ip IS '등록 요청 IP; 검증할 수 없으면 NULL';
COMMENT ON COLUMN public.sys_permission_history.updated_by IS '공통 표준 컬럼; 감사 이력은 항상 NULL';
COMMENT ON COLUMN public.sys_permission_history.updated_at IS '공통 표준 컬럼; 감사 이력은 항상 NULL';
COMMENT ON COLUMN public.sys_permission_history.updated_ip IS '공통 표준 컬럼; 감사 이력은 항상 NULL';
ALTER TABLE public.sys_permission_history OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_permission_history TO church_owner;
