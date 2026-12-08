-- DROP TABLE public.hrm_person;

CREATE TABLE public.hrm_person (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	person_key bpchar(80) DEFAULT encode(gen_random_bytes(40), 'hex'::text) NOT NULL,
	employee_no varchar(30) NOT NULL,
	name_ko varchar(100) NOT NULL,
	name_en varchar(100) NULL,
	name_hanja varchar(100) NULL,
	dept_cd varchar(30) NULL,
	grade_code varchar(30) NULL,
	position_code varchar(30) NULL,
	employment_type_code varchar(30) NULL,
	service_status_code varchar(30) NULL,
	rrn_ciphertext bytea NULL,
	rrn_hash_sha256 bpchar(64) NULL,
	postal_code varchar(10) NULL,
	address_line1 varchar(255) NULL,
	address_line2 varchar(255) NULL,
	birth_date date NULL,
	gender_code bpchar(1) NULL,
	hire_date date NULL,
	retire_date date NULL,
	promotion_date date NULL,
	photo_url text NULL,
	profile_photo_url text NULL,
	reg_user varchar(50) DEFAULT 'SYSTEM'::character varying NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
	reg_ip inet NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
	upd_ip inet NULL,
	ai_profile jsonb DEFAULT '{}'::jsonb NOT NULL,
	extra_attributes jsonb DEFAULT '{}'::jsonb NOT NULL,
	job_title_code varchar(7) NULL,
	applied_assignment_key bpchar(80) NULL,
	applied_assignment_version int8 NULL,
	next_concurrent_number int8 DEFAULT 1 NOT NULL,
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
	CONSTRAINT ck_hrm_person_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_gender_code CHECK (((gender_code IS NULL) OR (gender_code = ANY (ARRAY['M'::bpchar, 'F'::bpchar, 'O'::bpchar, 'U'::bpchar])))),
	CONSTRAINT ck_person_key_hex CHECK ((person_key ~ '^[0-9a-f]{80}$'::text)),
	CONSTRAINT ck_promotion_date CHECK (((promotion_date IS NULL) OR (hire_date IS NULL) OR (promotion_date >= hire_date))),
	CONSTRAINT ck_retire_date CHECK (((retire_date IS NULL) OR (hire_date IS NULL) OR (retire_date >= hire_date))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_person PRIMARY KEY (tenant_id, branch_id, person_key)
);

CREATE INDEX ix_hrm_person_ai_profile_gin ON public.hrm_person USING gin (ai_profile);
CREATE INDEX ix_hrm_person_birth_date ON public.hrm_person USING btree (birth_date);
CREATE INDEX ix_hrm_person_dept_cd ON public.hrm_person USING btree (dept_cd);
CREATE INDEX ix_hrm_person_extra_attributes_gin ON public.hrm_person USING gin (extra_attributes);
CREATE INDEX ix_hrm_person_hire_date ON public.hrm_person USING btree (hire_date);
CREATE INDEX ix_hrm_person_name_en_trgm ON public.hrm_person USING gin (name_en gin_trgm_ops);
CREATE INDEX ix_hrm_person_name_ko ON public.hrm_person USING btree (name_ko);
CREATE INDEX ix_hrm_person_name_ko_trgm ON public.hrm_person USING gin (name_ko gin_trgm_ops);
CREATE INDEX ix_hrm_person_reg_dtm ON public.hrm_person USING btree (reg_dtm DESC);
CREATE UNIQUE INDEX uq_hrm_person_employee_no ON public.hrm_person USING btree (tenant_id, branch_id, employee_no);

COMMENT ON TABLE public.hrm_person IS '인사 기본 테이블 (내부키: 40byte 난수, 노출키: 사번 분리)';

COMMENT ON COLUMN public.hrm_person.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_person.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_person.person_key IS '내부 시스템 식별키(40byte 난수의 HEX 80자리)';
COMMENT ON COLUMN public.hrm_person.employee_no IS '사번 (사용자 노출/업무용 식별자)';
COMMENT ON COLUMN public.hrm_person.name_ko IS '이름(한글, 필수)';
COMMENT ON COLUMN public.hrm_person.name_en IS '영문 이름';
COMMENT ON COLUMN public.hrm_person.name_hanja IS '한문 이름';
COMMENT ON COLUMN public.hrm_person.dept_cd IS '부서코드';
COMMENT ON COLUMN public.hrm_person.grade_code IS '직급 코드(공통코드 102-xxx 참조)';
COMMENT ON COLUMN public.hrm_person.position_code IS '직위 코드(공통코드 103-xxx 참조)';
COMMENT ON COLUMN public.hrm_person.employment_type_code IS '고용형태 코드(공통코드 104-xxx 참조)';
COMMENT ON COLUMN public.hrm_person.service_status_code IS '재직구분 코드(공통코드 101-xxx 참조)';
COMMENT ON COLUMN public.hrm_person.rrn_ciphertext IS '주민등록번호 암호문 (평문 저장 금지)';
COMMENT ON COLUMN public.hrm_person.rrn_hash_sha256 IS '주민등록번호 SHA-256 해시 (중복검사/탐색용)';
COMMENT ON COLUMN public.hrm_person.postal_code IS '우편번호';
COMMENT ON COLUMN public.hrm_person.address_line1 IS '주소1';
COMMENT ON COLUMN public.hrm_person.address_line2 IS '주소2(상세주소)';
COMMENT ON COLUMN public.hrm_person.birth_date IS '생년월일';
COMMENT ON COLUMN public.hrm_person.gender_code IS '성별 코드(M/F/O/U)';
COMMENT ON COLUMN public.hrm_person.hire_date IS '입사일자';
COMMENT ON COLUMN public.hrm_person.retire_date IS '퇴사일자';
COMMENT ON COLUMN public.hrm_person.promotion_date IS '최근 승진일자';
COMMENT ON COLUMN public.hrm_person.photo_url IS '원본 사진 경로 또는 URL';
COMMENT ON COLUMN public.hrm_person.profile_photo_url IS '프로필사진 경로 또는 URL';
COMMENT ON COLUMN public.hrm_person.reg_user IS '등록자';
COMMENT ON COLUMN public.hrm_person.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.hrm_person.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.hrm_person.upd_user IS '수정자';
COMMENT ON COLUMN public.hrm_person.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.hrm_person.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.hrm_person.ai_profile IS 'AI 활용용 요약/태그/점수';
COMMENT ON COLUMN public.hrm_person.extra_attributes IS '확장 속성(JSONB)';
COMMENT ON COLUMN public.hrm_person.job_title_code IS '직책 코드';
COMMENT ON COLUMN public.hrm_person.applied_assignment_key IS '마지막 적용 발령키, 적용 버전과 함께 중복/오래된 이력 재적용 방지';
COMMENT ON COLUMN public.hrm_person.applied_assignment_version IS '적용 발령 버전';
COMMENT ON COLUMN public.hrm_person.next_concurrent_number IS '다음 겸직 번호';
COMMENT ON COLUMN public.hrm_person.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_person.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_person.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_person.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_person.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_person.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_person.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_person.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_person.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_person OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_person TO church_owner;
