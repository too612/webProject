-- DROP TABLE public.hrm_education;

CREATE TABLE public.hrm_education (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	education_key bpchar(80) NOT NULL,
	person_key bpchar(80) NOT NULL,
	employee_no varchar(30) NOT NULL,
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
	is_final_education bool DEFAULT false NULL,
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
	CONSTRAINT ck_hrm_education_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT hrm_education_del_yn_check CHECK ((del_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_education PRIMARY KEY (tenant_id, branch_id, education_key)
);

CREATE INDEX idx_hrm_education_del_yn ON public.hrm_education USING btree (del_yn);
CREATE INDEX idx_hrm_education_employee_no ON public.hrm_education USING btree (employee_no);
CREATE INDEX idx_hrm_education_is_final_education ON public.hrm_education USING btree (is_final_education);
CREATE INDEX idx_hrm_education_person_key ON public.hrm_education USING btree (person_key);
CREATE INDEX idx_hrm_education_school_type_code ON public.hrm_education USING btree (school_type_code);

ALTER TABLE public.hrm_education ADD CONSTRAINT fk_hrm_education_person_key FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES public.hrm_person(tenant_id, branch_id, person_key) ON DELETE CASCADE ON UPDATE CASCADE;

COMMENT ON TABLE public.hrm_education IS '학력 정보';

COMMENT ON COLUMN public.hrm_education.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_education.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_education.education_key IS '학력키 (80글자 HEX, UUID 형식)';
COMMENT ON COLUMN public.hrm_education.person_key IS '사람키 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_education.employee_no IS '직원번호 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_education.school_type_code IS '학교구분 (공통코드 110)';
COMMENT ON COLUMN public.hrm_education.admission_date IS '입학일';
COMMENT ON COLUMN public.hrm_education.graduation_date IS '졸업일';
COMMENT ON COLUMN public.hrm_education.school_name IS '학교명';
COMMENT ON COLUMN public.hrm_education.graduation_status_code IS '졸업구분 (공통코드 120)';
COMMENT ON COLUMN public.hrm_education.degree_code IS '학위 (공통코드 130)';
COMMENT ON COLUMN public.hrm_education.field_code IS '계열 (공통코드 140)';
COMMENT ON COLUMN public.hrm_education.major IS '전공';
COMMENT ON COLUMN public.hrm_education.credits_earned IS '학점 취득';
COMMENT ON COLUMN public.hrm_education.credits_total IS '학점 총';
COMMENT ON COLUMN public.hrm_education.minor IS '부전공';
COMMENT ON COLUMN public.hrm_education.country_code IS '국가코드';
COMMENT ON COLUMN public.hrm_education.is_final_education IS '최종학력 여부 (1명당 1개만 Y)';
COMMENT ON COLUMN public.hrm_education.remark IS '비고';
COMMENT ON COLUMN public.hrm_education.del_yn IS '삭제여부';
COMMENT ON COLUMN public.hrm_education.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.hrm_education.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.hrm_education.reg_user_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.hrm_education.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.hrm_education.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.hrm_education.upd_user_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.hrm_education.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_education.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_education.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_education.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_education.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_education.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_education.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_education.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_education.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_education OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_education TO church_owner;
