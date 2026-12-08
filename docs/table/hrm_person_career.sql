-- DROP TABLE public.hrm_person_career;

CREATE TABLE public.hrm_person_career (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    career_key char(80) NOT NULL,
    person_key char(80) NOT NULL,
    hire_date date NOT NULL,
    retire_date date NULL,
    organization_name varchar(200) NOT NULL,
    employment_type_code varchar(7) NULL,
    job_title varchar(100) NULL,
    job_responsibility text NULL,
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
    CONSTRAINT ck_hrm_person_career_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_hrm_person_career_updater CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_hrm_person_career_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_hrm_person_career PRIMARY KEY (tenant_id, branch_id, career_key),

    -- FOREIGN KEY
    CONSTRAINT fk_hrm_person_career_person FOREIGN KEY (tenant_id, branch_id, person_key)
        REFERENCES public.hrm_person (tenant_id, branch_id, person_key)
);

CREATE INDEX idx_hrm_person_career_person ON public.hrm_person_career (tenant_id, branch_id, person_key);

COMMENT ON TABLE public.hrm_person_career IS '기관·사업장별 인사 경력';

COMMENT ON COLUMN public.hrm_person_career.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_person_career.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_person_career.career_key IS '경력 키';
COMMENT ON COLUMN public.hrm_person_career.person_key IS '인사 내부 키';
COMMENT ON COLUMN public.hrm_person_career.hire_date IS '입사 날짜';
COMMENT ON COLUMN public.hrm_person_career.retire_date IS '퇴직 날짜';
COMMENT ON COLUMN public.hrm_person_career.organization_name IS '기관 이름';
COMMENT ON COLUMN public.hrm_person_career.employment_type_code IS '고용 유형 코드';
COMMENT ON COLUMN public.hrm_person_career.job_title IS '직책명';
COMMENT ON COLUMN public.hrm_person_career.job_responsibility IS '담당 업무';
COMMENT ON COLUMN public.hrm_person_career.remark IS '비고';
COMMENT ON COLUMN public.hrm_person_career.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_person_career.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_person_career.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_career.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_career.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_person_career.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_person_career.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_career.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_person_career.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_person_career OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_person_career TO church_owner;
