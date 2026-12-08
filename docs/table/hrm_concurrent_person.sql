-- DROP TABLE public.hrm_concurrent_person;

CREATE TABLE public.hrm_concurrent_person (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	concurrent_key bpchar(80) NOT NULL,
	person_key bpchar(80) NOT NULL,
	employee_no varchar(64) NOT NULL,
	concurrent_number int8 NOT NULL,
	dept_cd varchar(30) NULL,
	grade_code varchar(7) NULL,
	position_code varchar(7) NULL,
	employment_type_code varchar(7) NULL,
	job_title_code varchar(7) NULL,
	service_status_code varchar(7) NULL,
	retire_date date NULL,
	applied_assignment_key bpchar(80) NULL,
	applied_assignment_version int8 NULL,
	del_yn bpchar(1) DEFAULT 'N'::bpchar NOT NULL,
	reg_user varchar(50) NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
	reg_ip inet NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
	upd_ip inet NULL,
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
	CONSTRAINT ck_hrm_concurrent_person_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_hrm_concurrent_applied_pair CHECK ((((applied_assignment_key IS NULL) AND (applied_assignment_version IS NULL)) OR ((applied_assignment_key IS NOT NULL) AND (applied_assignment_version IS NOT NULL)))),
	CONSTRAINT hrm_concurrent_person_concurrent_number_check CHECK ((concurrent_number > 0)),
	CONSTRAINT hrm_concurrent_person_del_yn_check CHECK ((del_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_concurrent_person PRIMARY KEY (tenant_id, branch_id, concurrent_key),

	-- UNIQUE
	CONSTRAINT hrm_concurrent_person_employee_no_key UNIQUE (tenant_id, branch_id, employee_no),
	CONSTRAINT uq_hrm_concurrent_person_identity UNIQUE (tenant_id, branch_id, person_key, concurrent_key),
	CONSTRAINT uq_hrm_concurrent_person_number UNIQUE (tenant_id, branch_id, person_key, concurrent_number)
);

CREATE INDEX ix_hrm_concurrent_person_person ON public.hrm_concurrent_person USING btree (person_key);

ALTER TABLE public.hrm_concurrent_person ADD CONSTRAINT hrm_concurrent_person_person_key_fkey FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES public.hrm_person(tenant_id, branch_id, person_key);

COMMENT ON TABLE public.hrm_concurrent_person IS '기존 직원 겸직 정보';

COMMENT ON COLUMN public.hrm_concurrent_person.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_concurrent_person.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_concurrent_person.concurrent_key IS '겸직 키';
COMMENT ON COLUMN public.hrm_concurrent_person.person_key IS '인사 내부 키';
COMMENT ON COLUMN public.hrm_concurrent_person.employee_no IS '직원 번호';
COMMENT ON COLUMN public.hrm_concurrent_person.concurrent_number IS '직원별 겸직 순번';
COMMENT ON COLUMN public.hrm_concurrent_person.dept_cd IS '기존 부서 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.grade_code IS '직급 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.position_code IS '직위 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.employment_type_code IS '고용 유형 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.job_title_code IS '직책 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.service_status_code IS '재직 상태 코드';
COMMENT ON COLUMN public.hrm_concurrent_person.retire_date IS '퇴직 날짜';
COMMENT ON COLUMN public.hrm_concurrent_person.applied_assignment_key IS '적용 발령 키';
COMMENT ON COLUMN public.hrm_concurrent_person.applied_assignment_version IS '적용 발령 버전';
COMMENT ON COLUMN public.hrm_concurrent_person.del_yn IS '기존 삭제 여부(Y/N)';
COMMENT ON COLUMN public.hrm_concurrent_person.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.hrm_concurrent_person.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.hrm_concurrent_person.reg_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.hrm_concurrent_person.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.hrm_concurrent_person.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.hrm_concurrent_person.upd_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.hrm_concurrent_person.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_concurrent_person.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_concurrent_person.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_concurrent_person.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_concurrent_person.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_concurrent_person.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_concurrent_person.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_concurrent_person.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_concurrent_person.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_concurrent_person OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_concurrent_person TO church_owner;
