-- DROP TABLE public.hrm_worship_time;

CREATE TABLE public.hrm_worship_time (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	time_id bigserial NOT NULL,
	category varchar(50) NOT NULL,
	title varchar(100) NOT NULL,
	"time" varchar(100) NOT NULL,
	note varchar(300) NULL,
	"location" varchar(100) NULL,
	order_no int4 DEFAULT 0 NOT NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	sort_order int4 DEFAULT 0 NOT NULL,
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
	CONSTRAINT ck_hrm_worship_time_order_no CHECK ((order_no >= 0)),
	CONSTRAINT ck_hrm_worship_time_sort_order CHECK ((sort_order >= 0)),
	CONSTRAINT ck_hrm_worship_time_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_hrm_worship_time_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_hrm_worship_time_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_worship_time PRIMARY KEY (tenant_id, branch_id, time_id)
);

CREATE INDEX ix_hrm_worship_time_order ON public.hrm_worship_time USING btree (order_no, sort_order);
CREATE INDEX idx_hrm_worship_time_scope_order ON public.hrm_worship_time (tenant_id, branch_id, order_no, sort_order);

COMMENT ON TABLE public.hrm_worship_time IS '예배시간 안내 테이블';

COMMENT ON COLUMN public.hrm_worship_time.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_worship_time.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_worship_time.time_id IS '시간 식별자';
COMMENT ON COLUMN public.hrm_worship_time.category IS '구분 (새벽예배, 주일예배, 월요예배, 수요예배, 금요예배, 성도모임 등)';
COMMENT ON COLUMN public.hrm_worship_time.title IS '예배명';
COMMENT ON COLUMN public.hrm_worship_time."time" IS '예배시간';
COMMENT ON COLUMN public.hrm_worship_time.note IS '비고';
COMMENT ON COLUMN public.hrm_worship_time."location" IS '장소';
COMMENT ON COLUMN public.hrm_worship_time.order_no IS '표시 순서';
COMMENT ON COLUMN public.hrm_worship_time.use_yn IS '사용여부(Y/N)';
COMMENT ON COLUMN public.hrm_worship_time.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.hrm_worship_time.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.hrm_worship_time.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.hrm_worship_time.reg_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.hrm_worship_time.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.hrm_worship_time.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.hrm_worship_time.upd_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.hrm_worship_time.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_worship_time.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_worship_time.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_worship_time.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_worship_time.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_worship_time.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_worship_time.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_worship_time.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_worship_time.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_worship_time OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_worship_time TO church_owner;
