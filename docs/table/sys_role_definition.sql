-- DROP TABLE public.sys_role_definition;

CREATE TABLE public.sys_role_definition (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    role_id varchar(30) NOT NULL,
    role_name varchar(100) NOT NULL,
    sort_order integer NOT NULL DEFAULT 0,
    is_active boolean NOT NULL DEFAULT true,
    description text NULL,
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
    CONSTRAINT ck_sys_role_definition_id CHECK (length(trim(role_id)) > 0),
    CONSTRAINT ck_sys_role_definition_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_role_definition_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_role_definition PRIMARY KEY (tenant_id, branch_id, role_id)
);

COMMENT ON TABLE public.sys_role_definition IS '기관·사업장별 역할 정의';

COMMENT ON COLUMN public.sys_role_definition.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_role_definition.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_role_definition.role_id IS '역할 식별자';
COMMENT ON COLUMN public.sys_role_definition.role_name IS '역할 이름';
COMMENT ON COLUMN public.sys_role_definition.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.sys_role_definition.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_role_definition.description IS '설명';
COMMENT ON COLUMN public.sys_role_definition.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_role_definition.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_role_definition.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_role_definition.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_role_definition.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_role_definition.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_role_definition.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_role_definition.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_role_definition.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_role_definition OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_role_definition TO church_owner;
