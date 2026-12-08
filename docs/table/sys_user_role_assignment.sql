-- DROP TABLE public.sys_user_role_assignment;

CREATE TABLE public.sys_user_role_assignment (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    user_seq bigint NOT NULL,
    role_id varchar(30) NOT NULL,
    is_primary boolean NOT NULL DEFAULT true,
    is_active boolean NOT NULL DEFAULT true,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,

    -- CHECK
    CONSTRAINT ck_sys_user_role_assignment_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_user_role_assignment_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_user_role_assignment PRIMARY KEY (tenant_id, branch_id, user_seq, role_id),

    -- FOREIGN KEY
    CONSTRAINT fk_sys_user_role_assignment_user FOREIGN KEY (tenant_id, branch_id, user_seq)
        REFERENCES public.sys_user (tenant_id, branch_id, user_seq),
    CONSTRAINT fk_sys_user_role_assignment_role FOREIGN KEY (tenant_id, branch_id, role_id)
        REFERENCES public.sys_role_definition (tenant_id, branch_id, role_id)
);

CREATE INDEX idx_sys_user_role_assignment_role
    ON public.sys_user_role_assignment (tenant_id, branch_id, role_id);

COMMENT ON TABLE public.sys_user_role_assignment IS '기관·사업장별 사용자 역할 부여';

COMMENT ON COLUMN public.sys_user_role_assignment.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_user_role_assignment.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_user_role_assignment.user_seq IS '내부 계정 번호';
COMMENT ON COLUMN public.sys_user_role_assignment.role_id IS '역할 식별자';
COMMENT ON COLUMN public.sys_user_role_assignment.is_primary IS '대표 항목 여부';
COMMENT ON COLUMN public.sys_user_role_assignment.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_user_role_assignment.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_user_role_assignment.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_user_role_assignment.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role_assignment.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role_assignment.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_user_role_assignment.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_user_role_assignment.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role_assignment.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_user_role_assignment.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_user_role_assignment OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_user_role_assignment TO church_owner;
