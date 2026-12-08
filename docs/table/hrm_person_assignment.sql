-- DROP TABLE public.hrm_person_assignment;

CREATE TABLE public.hrm_person_assignment (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    assignment_key char(80) NOT NULL,
    person_key char(80) NOT NULL,
    employee_no_snapshot varchar(64) NOT NULL,
    concurrent_key char(80) NULL,
    assignment_date date NOT NULL,
    assignment_order integer NOT NULL,
    assignment_type_code varchar(7) NOT NULL,
    department_key char(80) NOT NULL,
    grade_code varchar(7) NOT NULL,
    position_code varchar(7) NULL,
    employment_type_code varchar(7) NULL,
    job_title_code varchar(7) NULL,
    assignment_content text NULL,
    assignment_end_date date NULL,
    dispatch_country_code varchar(2) NULL,
    remark text NULL,
    version bigint NOT NULL DEFAULT 0,
    historical_reason text NULL,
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
    CONSTRAINT ck_hrm_person_assignment_order CHECK (assignment_order > 0),
    CONSTRAINT ck_hrm_person_assignment_version CHECK (version >= 0),
    CONSTRAINT ck_hrm_person_assignment_dates CHECK (assignment_end_date IS NULL OR assignment_end_date >= assignment_date),
    CONSTRAINT ck_hrm_person_assignment_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_hrm_person_assignment_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_hrm_person_assignment PRIMARY KEY (tenant_id, branch_id, assignment_key),

    -- FOREIGN KEY
    CONSTRAINT fk_hrm_person_assignment_person FOREIGN KEY (tenant_id, branch_id, person_key)
        REFERENCES public.hrm_person (tenant_id, branch_id, person_key),
    CONSTRAINT fk_hrm_person_assignment_concurrent FOREIGN KEY (tenant_id, branch_id, person_key, concurrent_key)
        REFERENCES public.hrm_person_concurrent (tenant_id, branch_id, person_key, concurrent_key),
    CONSTRAINT fk_hrm_person_assignment_department FOREIGN KEY (tenant_id, branch_id, department_key)
        REFERENCES public.hrm_org_dept (tenant_id, branch_id, dept_key)
);

CREATE UNIQUE INDEX uidx_hrm_person_assignment_main_order
    ON public.hrm_person_assignment (tenant_id, branch_id, person_key, assignment_date, assignment_order)
    WHERE NOT is_deleted AND concurrent_key IS NULL;
CREATE UNIQUE INDEX uidx_hrm_person_assignment_concurrent_order
    ON public.hrm_person_assignment (tenant_id, branch_id, concurrent_key, assignment_date, assignment_order)
    WHERE NOT is_deleted AND concurrent_key IS NOT NULL;
CREATE INDEX idx_hrm_person_assignment_due
    ON public.hrm_person_assignment (tenant_id, branch_id, person_key, concurrent_key, assignment_date DESC, assignment_order DESC)
    WHERE NOT is_deleted;
CREATE INDEX idx_hrm_person_assignment_department
    ON public.hrm_person_assignment (tenant_id, branch_id, department_key);

COMMENT ON TABLE public.hrm_person_assignment IS '기관·사업장별 본직·겸직 발령; 기존 hrm_assignment 병행 보존';

COMMENT ON COLUMN public.hrm_person_assignment.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_person_assignment.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_key IS '발령 키';
COMMENT ON COLUMN public.hrm_person_assignment.person_key IS '인사 내부 키';
COMMENT ON COLUMN public.hrm_person_assignment.employee_no_snapshot IS '발령 당시 본직 또는 겸직 사번 스냅샷; 인사 현재 사번과 구분';
COMMENT ON COLUMN public.hrm_person_assignment.concurrent_key IS '겸직 키';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_date IS '발령 날짜';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_order IS '발령 순서';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_type_code IS '발령 유형 코드';
COMMENT ON COLUMN public.hrm_person_assignment.department_key IS '조직개편별 부서 내부키; 부서코드만으로 조직개편을 추측하지 않음';
COMMENT ON COLUMN public.hrm_person_assignment.grade_code IS '직급 코드';
COMMENT ON COLUMN public.hrm_person_assignment.position_code IS '직위 코드';
COMMENT ON COLUMN public.hrm_person_assignment.employment_type_code IS '고용 유형 코드';
COMMENT ON COLUMN public.hrm_person_assignment.job_title_code IS '직책 코드';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_content IS '발령 본문';
COMMENT ON COLUMN public.hrm_person_assignment.assignment_end_date IS '설명용 종료일; 도래 발령 적용 제외나 원복 조건으로 사용하지 않음';
COMMENT ON COLUMN public.hrm_person_assignment.dispatch_country_code IS '파견 국가 코드';
COMMENT ON COLUMN public.hrm_person_assignment.remark IS '비고';
COMMENT ON COLUMN public.hrm_person_assignment.version IS '버전';
COMMENT ON COLUMN public.hrm_person_assignment.historical_reason IS '과거 사유';
COMMENT ON COLUMN public.hrm_person_assignment.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.hrm_person_assignment.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_person_assignment.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_person_assignment.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_assignment.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_assignment.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_person_assignment.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_person_assignment.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_person_assignment.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_person_assignment.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_person_assignment OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_person_assignment TO church_owner;
