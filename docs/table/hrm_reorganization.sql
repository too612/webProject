-- DROP TABLE public.hrm_reorganization;

CREATE TABLE public.hrm_reorganization (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    reorganization_key char(80) NOT NULL DEFAULT encode(gen_random_bytes(40), 'hex'),
    reorganization_date date NOT NULL,
    is_confirmed boolean NOT NULL DEFAULT false,
    is_active boolean NOT NULL DEFAULT true,
    title varchar(200) NULL,
    remark text NULL,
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
    CONSTRAINT ck_hrm_reorganization_key CHECK (reorganization_key ~ '^[0-9a-f]{80}$'),
    CONSTRAINT ck_hrm_reorganization_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_hrm_reorganization_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_hrm_reorganization PRIMARY KEY (tenant_id, branch_id, reorganization_key),

    -- UNIQUE
    CONSTRAINT uq_hrm_reorganization_date UNIQUE (tenant_id, branch_id, reorganization_date)
);

COMMENT ON TABLE public.hrm_reorganization IS '기관·사업장별 조직개편';

COMMENT ON COLUMN public.hrm_reorganization.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_reorganization.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_reorganization.reorganization_key IS '조직개편 키';
COMMENT ON COLUMN public.hrm_reorganization.reorganization_date IS '조직개편 날짜';
COMMENT ON COLUMN public.hrm_reorganization.is_confirmed IS '확정 여부';
COMMENT ON COLUMN public.hrm_reorganization.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.hrm_reorganization.title IS '제목';
COMMENT ON COLUMN public.hrm_reorganization.remark IS '비고';
COMMENT ON COLUMN public.hrm_reorganization.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_reorganization.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_reorganization.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_reorganization.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_reorganization.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_reorganization.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_reorganization.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_reorganization.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_reorganization.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_reorganization OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_reorganization TO church_owner;
