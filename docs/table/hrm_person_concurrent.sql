-- DROP TABLE public.hrm_person_concurrent;

CREATE TABLE public.hrm_person_concurrent (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    concurrent_key char(80) NOT NULL,
    person_key char(80) NOT NULL,
    concurrent_employee_no varchar(64) NOT NULL,
    concurrent_number bigint NOT NULL,
    department_code varchar(30) NULL,
    grade_code varchar(7) NULL,
    position_code varchar(7) NULL,
    employment_type_code varchar(7) NULL,
    job_title_code varchar(7) NULL,
    service_status_code varchar(7) NULL,
    retire_date date NULL,
    applied_assignment_key char(80) NULL,
    applied_assignment_version bigint NULL,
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
    CONSTRAINT ck_hrm_person_concurrent_number CHECK (concurrent_number > 0),
    CONSTRAINT ck_hrm_person_concurrent_applied_pair CHECK (
        (applied_assignment_key IS NULL AND applied_assignment_version IS NULL)
        OR (applied_assignment_key IS NOT NULL AND applied_assignment_version IS NOT NULL)
    ),
    CONSTRAINT ck_hrm_person_concurrent_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_hrm_person_concurrent_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_hrm_person_concurrent PRIMARY KEY (tenant_id, branch_id, concurrent_key),

    -- UNIQUE
    CONSTRAINT uq_hrm_person_concurrent_identity UNIQUE (tenant_id, branch_id, person_key, concurrent_key),
    CONSTRAINT uq_hrm_person_concurrent_number UNIQUE (tenant_id, branch_id, person_key, concurrent_number),
    CONSTRAINT uq_hrm_person_concurrent_employee_no UNIQUE (tenant_id, branch_id, concurrent_employee_no),

    -- FOREIGN KEY
    CONSTRAINT fk_hrm_person_concurrent_person FOREIGN KEY (tenant_id, branch_id, person_key)
        REFERENCES public.hrm_person (tenant_id, branch_id, person_key)
);

COMMENT ON TABLE public.hrm_person_concurrent IS '기관·사업장별 인사 겸직';

COMMENT ON COLUMN public.hrm_person_concurrent.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_person_concurrent.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_person_concurrent.concurrent_key IS '겸직 키';
COMMENT ON COLUMN public.hrm_person_concurrent.person_key IS '인사 내부 키';
COMMENT ON COLUMN public.hrm_person_concurrent.concurrent_employee_no IS '직원 사번과 구분되는 겸직 사번';
COMMENT ON COLUMN public.hrm_person_concurrent.concurrent_number IS '직원별 겸직 순번';
COMMENT ON COLUMN public.hrm_person_concurrent.department_code IS '부서 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.grade_code IS '직급 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.position_code IS '직위 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.employment_type_code IS '고용 유형 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.job_title_code IS '직책 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.service_status_code IS '재직 상태 코드';
COMMENT ON COLUMN public.hrm_person_concurrent.retire_date IS '퇴직 날짜';
COMMENT ON COLUMN public.hrm_person_concurrent.applied_assignment_key IS '적용 발령 키';
COMMENT ON COLUMN public.hrm_person_concurrent.applied_assignment_version IS '적용 발령 버전';
COMMENT ON COLUMN public.hrm_person_concurrent.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_person_concurrent.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_person_concurrent.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_concurrent.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_concurrent.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_person_concurrent.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_person_concurrent.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_concurrent.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_person_concurrent.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_person_concurrent OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_person_concurrent TO church_owner;
