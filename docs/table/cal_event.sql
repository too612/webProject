-- DROP TABLE public.cal_event;

CREATE TABLE public.cal_event (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	event_key bpchar(80) DEFAULT encode(gen_random_bytes(40), 'hex'::text) NOT NULL,
	category_cd varchar(30) NOT NULL,
	title varchar(200) NOT NULL,
	description text NULL,
	start_dtm timestamptz NOT NULL,
	end_dtm timestamptz NOT NULL,
	all_day_yn bpchar(1) DEFAULT 'N'::bpchar NOT NULL,
	location_nm varchar(200) NULL,
	color_cd varchar(20) DEFAULT 'indigo'::character varying NOT NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	reg_user varchar(50) DEFAULT 'SYSTEM'::character varying NOT NULL,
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
	CONSTRAINT ck_cal_event_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_cal_event_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),
	CONSTRAINT ck_cal_event_all_day_yn CHECK ((all_day_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_cal_event_key_hex CHECK ((event_key ~ '^[0-9a-f]{80}$'::text)),
	CONSTRAINT ck_cal_event_time_range CHECK ((end_dtm >= start_dtm)),
	CONSTRAINT ck_cal_event_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_cal_event PRIMARY KEY (tenant_id, branch_id, event_key)
);

CREATE INDEX ix_cal_event_category_cd ON public.cal_event USING btree (category_cd) WHERE (use_yn = 'Y'::bpchar);
CREATE INDEX ix_cal_event_reg_dtm ON public.cal_event USING btree (reg_dtm DESC);
CREATE INDEX ix_cal_event_time_range ON public.cal_event USING btree (start_dtm, end_dtm) WHERE (use_yn = 'Y'::bpchar);
CREATE INDEX idx_cal_event_scope_time ON public.cal_event (tenant_id, branch_id, start_dtm, end_dtm)
	WHERE use_yn = 'Y' AND NOT is_deleted;
CREATE INDEX idx_cal_event_scope_category ON public.cal_event (tenant_id, branch_id, category_cd)
	WHERE use_yn = 'Y' AND NOT is_deleted;

COMMENT ON TABLE public.cal_event IS '교회 행사 일정 마스터';

COMMENT ON COLUMN public.cal_event.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.cal_event.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.cal_event.event_key IS '일정 내부키(40byte 난수 HEX 80자리)';
COMMENT ON COLUMN public.cal_event.category_cd IS '행사 구분값(com_code.code, parent_code=401)';
COMMENT ON COLUMN public.cal_event.title IS '행사 제목';
COMMENT ON COLUMN public.cal_event.description IS '행사 내용';
COMMENT ON COLUMN public.cal_event.start_dtm IS '시작 일시';
COMMENT ON COLUMN public.cal_event.end_dtm IS '종료 일시';
COMMENT ON COLUMN public.cal_event.all_day_yn IS '종일 여부(Y/N)';
COMMENT ON COLUMN public.cal_event.location_nm IS '장소';
COMMENT ON COLUMN public.cal_event.color_cd IS '표시 색상(구분값의 색상을 저장한 스냅샷)';
COMMENT ON COLUMN public.cal_event.use_yn IS '사용 여부(Y/N, 소프트 삭제)';
COMMENT ON COLUMN public.cal_event.reg_user IS '등록자';
COMMENT ON COLUMN public.cal_event.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.cal_event.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.cal_event.upd_user IS '수정자';
COMMENT ON COLUMN public.cal_event.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.cal_event.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.cal_event.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.cal_event.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.cal_event.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.cal_event.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.cal_event.created_at IS '등록 시각';
COMMENT ON COLUMN public.cal_event.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.cal_event.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.cal_event.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.cal_event.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.cal_event OWNER TO church_owner;
GRANT ALL ON TABLE public.cal_event TO church_owner;
