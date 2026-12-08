-- DROP TABLE public.sys_program_role_permission;

CREATE TABLE public.sys_program_role_permission (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    role_id varchar(30) NOT NULL,
    program_id varchar(50) NOT NULL,
    can_read boolean NOT NULL DEFAULT false,
    can_write boolean NOT NULL DEFAULT false,
    can_update boolean NOT NULL DEFAULT false,
    can_delete boolean NOT NULL DEFAULT false,
    is_open boolean NOT NULL DEFAULT true,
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
    CONSTRAINT ck_sys_program_role_permission_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_program_role_permission_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_program_role_permission PRIMARY KEY (tenant_id, branch_id, role_id, program_id),

    -- FOREIGN KEY
    CONSTRAINT fk_sys_program_role_permission_role FOREIGN KEY (tenant_id, branch_id, role_id)
        REFERENCES public.sys_role_definition (tenant_id, branch_id, role_id),
    CONSTRAINT fk_sys_program_role_permission_program FOREIGN KEY (tenant_id, branch_id, program_id)
        REFERENCES public.sys_program_definition (tenant_id, branch_id, program_id)
);

CREATE INDEX idx_sys_program_role_permission_program
    ON public.sys_program_role_permission (tenant_id, branch_id, program_id);

COMMENT ON TABLE public.sys_program_role_permission IS '기관·사업장별 역할의 프로그램 권한';

COMMENT ON COLUMN public.sys_program_role_permission.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_program_role_permission.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_program_role_permission.role_id IS '역할 식별자';
COMMENT ON COLUMN public.sys_program_role_permission.program_id IS '프로그램 식별자';
COMMENT ON COLUMN public.sys_program_role_permission.can_read IS '조회 권한 여부';
COMMENT ON COLUMN public.sys_program_role_permission.can_write IS '등록 권한 여부';
COMMENT ON COLUMN public.sys_program_role_permission.can_update IS '수정 권한 여부';
COMMENT ON COLUMN public.sys_program_role_permission.can_delete IS '삭제 권한 여부';
COMMENT ON COLUMN public.sys_program_role_permission.is_open IS '공개 여부';
COMMENT ON COLUMN public.sys_program_role_permission.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_program_role_permission.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_program_role_permission.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_program_role_permission.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_program_role_permission.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_program_role_permission.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_program_role_permission.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_program_role_permission.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_program_role_permission.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_program_role_permission OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_program_role_permission TO church_owner;
