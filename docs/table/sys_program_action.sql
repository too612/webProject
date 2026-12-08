CREATE TABLE public.sys_program_action (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    program_id varchar(50) NOT NULL,
    action_code varchar(40) NOT NULL,
    action_name varchar(100) NOT NULL,
    is_active boolean NOT NULL DEFAULT false,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_sys_program_action PRIMARY KEY (tenant_id, branch_id, program_id, action_code),
    CONSTRAINT fk_sys_program_action_program_id FOREIGN KEY (tenant_id, branch_id, program_id)
        REFERENCES public.sys_program (tenant_id, branch_id, program_id),
    CONSTRAINT ck_sys_program_action_code CHECK (action_code ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT ck_sys_program_action_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_program_action_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND length(trim(deleted_by)) > 0 AND deleted_by IS NOT NULL)
    )
);
COMMENT ON TABLE public.sys_program_action IS '프로그램이 지원하는 액션; 비활성 액션은 역할·개인 권한으로 허용할 수 없음';
COMMENT ON COLUMN public.sys_program_action.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_program_action.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_program_action.program_id IS '화면·API 검사와 동일한 프로그램 식별자';
COMMENT ON COLUMN public.sys_program_action.action_code IS 'READ, CREATE, UPDATE, DELETE, EXPORT_EXCEL, EXPORT_PDF 등 확장 가능한 액션 코드';
COMMENT ON COLUMN public.sys_program_action.action_name IS '관리 화면에 표시할 액션명';
COMMENT ON COLUMN public.sys_program_action.is_active IS '프로그램의 액션 지원 여부';
COMMENT ON COLUMN public.sys_program_action.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_program_action.deleted_at IS '삭제 시각';
COMMENT ON COLUMN public.sys_program_action.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_program_action.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_program_action.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_program_action.created_ip IS '등록 요청 IP; 확인할 수 없으면 NULL';
COMMENT ON COLUMN public.sys_program_action.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_program_action.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_program_action.updated_ip IS '최종 수정 요청 IP';
ALTER TABLE public.sys_program_action OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_program_action TO church_owner;
