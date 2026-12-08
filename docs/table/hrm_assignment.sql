-- DROP TABLE public.hrm_assignment;

CREATE TABLE public.hrm_assignment (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	assignment_key bpchar(80) NOT NULL,
	person_key bpchar(80) NOT NULL,
	employee_no varchar(64) NOT NULL,
	assignment_date date NOT NULL,
	assignment_type_code varchar(7) NOT NULL,
	dept_cd varchar(30) NOT NULL,
	employment_type_code varchar(7) NULL,
	grade_code varchar(7) NOT NULL,
	position_code varchar(7) NULL,
	job_title_code varchar(7) NULL,
	assignment_content text NULL,
	assignment_end_date date NULL,
	concurrent_assignment_yn bpchar(1) DEFAULT 'N'::bpchar NULL,
	dispatch_country_code varchar(2) NULL,
	remark text NULL,
	del_yn bpchar(1) DEFAULT 'N'::bpchar NOT NULL,
	reg_user varchar(50) NOT NULL,
	reg_dtm timestamp DEFAULT now() NOT NULL,
	reg_user_ip varchar(50) NULL,
	upd_user varchar(50) NOT NULL,
	upd_dtm timestamp DEFAULT now() NOT NULL,
	upd_user_ip varchar(50) NULL,
	concurrent_key bpchar(80) NULL,
	assignment_order int4 DEFAULT 1 NOT NULL,
	"version" int8 DEFAULT 0 NOT NULL,
	historical_reason text NULL,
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
	CONSTRAINT ck_hrm_assignment_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT chk_assignment_date_range CHECK (((assignment_end_date IS NULL) OR (assignment_end_date >= assignment_date))),
	CONSTRAINT ck_hrm_assignment_order CHECK ((assignment_order > 0)),
	CONSTRAINT ck_hrm_assignment_scope CHECK ((((concurrent_assignment_yn = 'N'::bpchar) AND (concurrent_key IS NULL)) OR ((concurrent_assignment_yn = 'Y'::bpchar) AND (concurrent_key IS NOT NULL)))),
	CONSTRAINT ck_hrm_assignment_version CHECK ((version >= 0)),
	CONSTRAINT hrm_assignment_concurrent_assignment_yn_check CHECK ((concurrent_assignment_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT hrm_assignment_del_yn_check CHECK ((del_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_assignment PRIMARY KEY (tenant_id, branch_id, assignment_key)
);

CREATE INDEX idx_hrm_assignment_assignment_date ON public.hrm_assignment USING btree (assignment_date);
CREATE INDEX idx_hrm_assignment_assignment_type_code ON public.hrm_assignment USING btree (assignment_type_code);
CREATE INDEX idx_hrm_assignment_del_yn ON public.hrm_assignment USING btree (del_yn);
CREATE INDEX idx_hrm_assignment_dispatch_country_code ON public.hrm_assignment USING btree (dispatch_country_code);
CREATE INDEX idx_hrm_assignment_employee_no ON public.hrm_assignment USING btree (employee_no);
CREATE INDEX idx_hrm_assignment_grade_code ON public.hrm_assignment USING btree (grade_code);
CREATE INDEX idx_hrm_assignment_person_key ON public.hrm_assignment USING btree (person_key);
CREATE INDEX ix_hrm_assignment_due ON public.hrm_assignment USING btree (person_key, concurrent_key, assignment_date DESC, assignment_order DESC) WHERE (del_yn = 'N'::bpchar);
CREATE UNIQUE INDEX uq_hrm_assignment_concurrent_order ON public.hrm_assignment USING btree (tenant_id, branch_id, concurrent_key, assignment_date, assignment_order) WHERE ((del_yn = 'N'::bpchar) AND (concurrent_key IS NOT NULL));
CREATE UNIQUE INDEX uq_hrm_assignment_main_order ON public.hrm_assignment USING btree (tenant_id, branch_id, person_key, assignment_date, assignment_order) WHERE ((del_yn = 'N'::bpchar) AND (concurrent_key IS NULL));

ALTER TABLE public.hrm_assignment ADD CONSTRAINT fk_hrm_assignment_concurrent FOREIGN KEY (tenant_id, branch_id, person_key,concurrent_key) REFERENCES public.hrm_concurrent_person(tenant_id, branch_id, person_key,concurrent_key);
ALTER TABLE public.hrm_assignment ADD CONSTRAINT fk_hrm_assignment_person_key FOREIGN KEY (tenant_id, branch_id, person_key) REFERENCES public.hrm_person(tenant_id, branch_id, person_key) ON DELETE CASCADE ON UPDATE CASCADE;

COMMENT ON TABLE public.hrm_assignment IS '발령 정보';

COMMENT ON COLUMN public.hrm_assignment.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_assignment.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_assignment.assignment_key IS '발령키 (80글자 HEX, UUID 형식)';
COMMENT ON COLUMN public.hrm_assignment.person_key IS '사람키 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_assignment.employee_no IS '직원번호 (FK: hrm_person)';
COMMENT ON COLUMN public.hrm_assignment.assignment_date IS '발령일';
COMMENT ON COLUMN public.hrm_assignment.assignment_type_code IS '발령종류 (공통코드 105: 신규임용, 면직, 파견, 연수, 휴직)';
COMMENT ON COLUMN public.hrm_assignment.dept_cd IS '부서코드 (FK: hrm_org_dept.dept_cd)';
COMMENT ON COLUMN public.hrm_assignment.employment_type_code IS '고용형태 (공통코드 104)';
COMMENT ON COLUMN public.hrm_assignment.grade_code IS '직급 (공통코드 102)';
COMMENT ON COLUMN public.hrm_assignment.position_code IS '직위 (공통코드 103)';
COMMENT ON COLUMN public.hrm_assignment.job_title_code IS '직책 (공통코드 106)';
COMMENT ON COLUMN public.hrm_assignment.assignment_content IS '발령 본문';
COMMENT ON COLUMN public.hrm_assignment.assignment_end_date IS '설명용 종료일; 적용 제외나 원복 조건으로 사용하지 않음';
COMMENT ON COLUMN public.hrm_assignment.concurrent_assignment_yn IS '겸임여부';
COMMENT ON COLUMN public.hrm_assignment.dispatch_country_code IS '파견국가코드 (선교사용)';
COMMENT ON COLUMN public.hrm_assignment.remark IS '비고';
COMMENT ON COLUMN public.hrm_assignment.del_yn IS '삭제여부';
COMMENT ON COLUMN public.hrm_assignment.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.hrm_assignment.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.hrm_assignment.reg_user_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.hrm_assignment.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.hrm_assignment.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.hrm_assignment.upd_user_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.hrm_assignment.concurrent_key IS '겸직 키';
COMMENT ON COLUMN public.hrm_assignment.assignment_order IS '동일 대상/발령일 양수 순서; 도래일 DESC, 순서 DESC 최신 한 건만 적용';
COMMENT ON COLUMN public.hrm_assignment."version" IS '버전';
COMMENT ON COLUMN public.hrm_assignment.historical_reason IS '과거 사유';
COMMENT ON COLUMN public.hrm_assignment.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_assignment.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_assignment.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_assignment.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_assignment.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_assignment.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_assignment.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_assignment.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_assignment.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_assignment OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_assignment TO church_owner;
