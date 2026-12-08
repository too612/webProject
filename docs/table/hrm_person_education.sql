-- DROP TABLE public.hrm_person_education;

CREATE TABLE public.hrm_person_education (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    education_key char(80) NOT NULL,
    person_key char(80) NOT NULL,
    school_type_code varchar(7) NOT NULL,
    admission_date date NULL,
    graduation_date date NULL,
    school_name varchar(200) NOT NULL,
    graduation_status_code varchar(7) NULL,
    degree_code varchar(7) NULL,
    field_code varchar(7) NULL,
    major varchar(200) NULL,
    credits_earned numeric(5, 2) NULL,
    credits_total numeric(5, 2) NULL,
    minor varchar(200) NULL,
    country_code varchar(2) NULL,
    is_final_education boolean NULL DEFAULT false,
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
    CONSTRAINT ck_hrm_person_education_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_hrm_person_education_updater CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_hrm_person_education_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_hrm_person_education PRIMARY KEY (tenant_id, branch_id, education_key),

    -- FOREIGN KEY
    CONSTRAINT fk_hrm_person_education_person FOREIGN KEY (tenant_id, branch_id, person_key)
        REFERENCES public.hrm_person (tenant_id, branch_id, person_key)
);

CREATE INDEX idx_hrm_person_education_person ON public.hrm_person_education (tenant_id, branch_id, person_key);
CREATE INDEX idx_hrm_person_education_country ON public.hrm_person_education (tenant_id, branch_id, country_code);
CREATE UNIQUE INDEX uidx_hrm_person_education_final
    ON public.hrm_person_education (tenant_id, branch_id, person_key)
    WHERE is_final_education AND NOT is_deleted;

COMMENT ON TABLE public.hrm_person_education IS '기관·사업장별 인사 학력';

COMMENT ON COLUMN public.hrm_person_education.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_person_education.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_person_education.education_key IS '학력 키';
COMMENT ON COLUMN public.hrm_person_education.person_key IS '인사 내부 키';
COMMENT ON COLUMN public.hrm_person_education.school_type_code IS '학교 유형 코드';
COMMENT ON COLUMN public.hrm_person_education.admission_date IS '입학 날짜';
COMMENT ON COLUMN public.hrm_person_education.graduation_date IS '졸업 날짜';
COMMENT ON COLUMN public.hrm_person_education.school_name IS '학교 이름';
COMMENT ON COLUMN public.hrm_person_education.graduation_status_code IS '졸업 상태 코드';
COMMENT ON COLUMN public.hrm_person_education.degree_code IS '학위 코드';
COMMENT ON COLUMN public.hrm_person_education.field_code IS '계열 코드';
COMMENT ON COLUMN public.hrm_person_education.major IS '전공';
COMMENT ON COLUMN public.hrm_person_education.credits_earned IS '학점 취득';
COMMENT ON COLUMN public.hrm_person_education.credits_total IS '학점 총';
COMMENT ON COLUMN public.hrm_person_education.minor IS '부전공';
COMMENT ON COLUMN public.hrm_person_education.country_code IS '국가 코드';
COMMENT ON COLUMN public.hrm_person_education.is_final_education IS '최종 학력 여부';
COMMENT ON COLUMN public.hrm_person_education.remark IS '비고';
COMMENT ON COLUMN public.hrm_person_education.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_person_education.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_person_education.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_education.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_education.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_person_education.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_person_education.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_education.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_person_education.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_person_education OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_person_education TO church_owner;
