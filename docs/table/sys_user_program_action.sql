CREATE TABLE public.sys_user_program_action (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    user_seq bigint NOT NULL,
    program_id varchar(50) NOT NULL,
    action_code varchar(40) NOT NULL,
    is_allowed boolean NOT NULL DEFAULT false,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_sys_user_program_action PRIMARY KEY (tenant_id, branch_id, user_seq, program_id, action_code),
    CONSTRAINT fk_sys_user_program_action_user_seq FOREIGN KEY (tenant_id, branch_id, user_seq)
        REFERENCES public.sys_user (tenant_id, branch_id, user_seq),
    CONSTRAINT fk_sys_user_program_action_program_action FOREIGN KEY (tenant_id, branch_id, program_id, action_code)
        REFERENCES public.sys_program_action (tenant_id, branch_id, program_id, action_code),
    CONSTRAINT ck_sys_user_program_action_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_user_program_action_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    )
);
CREATE INDEX idx_sys_user_program_action_program_action
    ON public.sys_user_program_action (tenant_id, branch_id, program_id, action_code);
COMMENT ON TABLE public.sys_user_program_action IS '사용자 직접 프로그램 액션 허용; 역할 허용과 OR 합산';
COMMENT ON COLUMN public.sys_user_program_action.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_user_program_action.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_user_program_action.user_seq IS '같은 사업장의 sys_user 내부 계정 번호';
COMMENT ON COLUMN public.sys_user_program_action.program_id IS '프로그램 식별자';
COMMENT ON COLUMN public.sys_user_program_action.action_code IS '프로그램에 등록된 액션 코드';
COMMENT ON COLUMN public.sys_user_program_action.is_allowed IS '직접 허용 여부; false는 역할의 허용을 차단하지 않음';
COMMENT ON COLUMN public.sys_user_program_action.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_user_program_action.deleted_at IS '삭제 시각';
COMMENT ON COLUMN public.sys_user_program_action.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_user_program_action.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_user_program_action.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_user_program_action.created_ip IS '등록 요청 IP';
COMMENT ON COLUMN public.sys_user_program_action.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_user_program_action.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_user_program_action.updated_ip IS '최종 수정 요청 IP';
ALTER TABLE public.sys_user_program_action OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_user_program_action TO church_owner;
