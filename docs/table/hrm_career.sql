-- DROP TABLE public.hrm_career;

CREATE TABLE public.hrm_career (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	career_key bpchar(80) NOT NULL,
	person_key bpchar(80) NOT NULL,
	employee_no varchar(30) NOT NULL,
	hire_date date NOT NULL,
	retire_date date NULL,
	company_name varchar(200) NOT NULL,
	employment_type_code varchar(7) NULL,
	job_title varchar(100) NULL,
	job_responsibility text NULL,
	remark text NULL,
	del_yn bpchar(1) DEFAULT 'N'::bpchar NOT NULL,
	reg_user varchar(50) NOT NULL,
	reg_dtm timestamp DEFAULT now() NOT NULL,
	reg_user_ip varchar(50) NULL,
	upd_user varchar(50) NOT NULL,
	upd_dtm timestamp DEFAULT now() NOT NULL,
	upd_user_ip varchar(50) NULL,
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
	CONSTRAINT ck_hrm_career_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT hrm_career_del_yn_check CHECK ((del_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_career PRIMARY KEY (tenant_id, branch_id, career_key)
);

CREATE INDEX idx_hrm_career_del_yn ON public.hrm_career USING btree (del_yn);
CREATE INDEX idx_hrm_career_employee_no ON public.hrm_career USING btree (employee_no);
CREATE INDEX idx_hrm_career_hire_date ON public.hrm_career USING btree (hire_date);
CREATE INDEX idx_hrm_career_person_key ON public.hrm_career USING btree (person_key);
CREATE INDEX idx_hrm_career_retire_date ON public.hrm_career USING btree (retire_date);

ALTER TABLE public.hrm_career ADD CONSTRAINT fk_hrm_career_person_key FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES public.hrm_person(tenant_id, branch_id, person_key) ON DELETE CASCADE ON UPDATE CASCADE;

COMMENT ON TABLE public.hrm_career IS '경력 정보';

COMMENT ON COLUMN public.hrm_career.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_career.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_career.career_key IS '경력키 (80글자 HEX, UUID 형식)';
COMMENT ON COLUMN public.hrm_career.person_key IS '사람키 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_career.employee_no IS '직원번호 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_career.hire_date IS '채용일';
COMMENT ON COLUMN public.hrm_career.retire_date IS '퇴직일';
COMMENT ON COLUMN public.hrm_career.company_name IS '회사명 또는 기관명';
COMMENT ON COLUMN public.hrm_career.employment_type_code IS '고용형태 (공통코드 104)';
COMMENT ON COLUMN public.hrm_career.job_title IS '직책 또는 직위';
COMMENT ON COLUMN public.hrm_career.job_responsibility IS '직무 책임';
COMMENT ON COLUMN public.hrm_career.remark IS '비고';
COMMENT ON COLUMN public.hrm_career.del_yn IS '삭제여부';
COMMENT ON COLUMN public.hrm_career.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.hrm_career.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.hrm_career.reg_user_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.hrm_career.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.hrm_career.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.hrm_career.upd_user_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.hrm_career.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_career.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_career.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_career.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_career.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_career.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_career.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_career.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_career.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_career OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_career TO church_owner;
