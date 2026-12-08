-- DROP TABLE public.sys_program_definition;

CREATE TABLE public.sys_program_definition (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    program_id varchar(50) NOT NULL,
    program_name varchar(200) NOT NULL,
    category_code varchar(20) NOT NULL,
    route_path varchar(500) NULL,
    open_status_code varchar(20) NOT NULL DEFAULT 'ACTIVE',
    is_active boolean NOT NULL DEFAULT true,
    sort_order integer NOT NULL DEFAULT 0,
    parent_program_id varchar(50) NULL,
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
    CONSTRAINT ck_sys_program_definition_id CHECK (length(trim(program_id)) > 0),
    CONSTRAINT ck_sys_program_definition_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_program_definition_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_program_definition PRIMARY KEY (tenant_id, branch_id, program_id)
);

CREATE INDEX idx_sys_program_definition_parent
    ON public.sys_program_definition (tenant_id, branch_id, parent_program_id);

COMMENT ON TABLE public.sys_program_definition IS '기관·사업장별 프로그램 정의';

COMMENT ON COLUMN public.sys_program_definition.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_program_definition.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_program_definition.program_id IS '프로그램 식별자';
COMMENT ON COLUMN public.sys_program_definition.program_name IS '프로그램 이름';
COMMENT ON COLUMN public.sys_program_definition.category_code IS '분류 코드';
COMMENT ON COLUMN public.sys_program_definition.route_path IS '라우트 경로';
COMMENT ON COLUMN public.sys_program_definition.open_status_code IS '공개 상태 코드';
COMMENT ON COLUMN public.sys_program_definition.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_program_definition.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.sys_program_definition.parent_program_id IS '상위 프로그램 식별자';
COMMENT ON COLUMN public.sys_program_definition.description IS '설명';
COMMENT ON COLUMN public.sys_program_definition.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_program_definition.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_program_definition.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_program_definition.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_program_definition.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_program_definition.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_program_definition.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_program_definition.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_program_definition.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_program_definition OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_program_definition TO church_owner;
