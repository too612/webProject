-- DROP TABLE public.com_code;

CREATE TABLE public.com_code (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	code varchar(7) NOT NULL,
	code_name varchar(100) NOT NULL,
	parent_code varchar(7) NOT NULL,
	category_code bpchar(3) NULL,
	extra1 varchar(200) NULL,
	extra2 varchar(200) NULL,
	extra3 varchar(200) NULL,
	extra4 varchar(200) NULL,
	extra5 varchar(200) NULL,
	extra6 varchar(200) NULL,
	extra7 varchar(200) NULL,
	extra8 varchar(200) NULL,
	extra9 varchar(200) NULL,
	extra10 varchar(200) NULL,
	remark text NULL,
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
	CONSTRAINT ck_com_code_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_com_code_category CHECK (((category_code IS NULL) OR (category_code ~ '^\d{3}$'::text))),
	CONSTRAINT ck_com_code_format CHECK (((code)::text ~ '^\d{3}(-\d{3})?$'::text)),
	CONSTRAINT ck_com_code_parent_format CHECK ((((parent_code)::text = '000'::text) OR ((parent_code)::text ~ '^\d{3}(-\d{3})?$'::text))),
	CONSTRAINT ck_com_code_parent_not_self CHECK ((((code)::text = '000'::text) OR ((code)::text <> (parent_code)::text))),
	CONSTRAINT ck_com_code_sort_order CHECK ((sort_order >= 0)),
	CONSTRAINT ck_com_code_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_com_code PRIMARY KEY (tenant_id, branch_id, code),

	-- UNIQUE
	CONSTRAINT uq_com_code_parent_name UNIQUE (tenant_id, branch_id, parent_code, code_name)
);

CREATE INDEX ix_com_code_category_code ON public.com_code USING btree (category_code, sort_order, code);
CREATE INDEX ix_com_code_code_name ON public.com_code USING btree (code_name);
CREATE INDEX ix_com_code_parent_code ON public.com_code USING btree (parent_code, sort_order, code);
CREATE INDEX ix_com_code_use_yn ON public.com_code USING btree (use_yn, sort_order, code);

COMMENT ON TABLE public.com_code IS '공통코드 테이블';

COMMENT ON COLUMN public.com_code.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_code.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_code.code IS '코드 (000 또는 000-000 형식)';
COMMENT ON COLUMN public.com_code.code_name IS '코드명(사용자 노출 텍스트)';
COMMENT ON COLUMN public.com_code.parent_code IS '상위코드 (최상위는 000)';
COMMENT ON COLUMN public.com_code.category_code IS '분류코드(업무분류 000 형식)';
COMMENT ON COLUMN public.com_code.extra1 IS '기타1';
COMMENT ON COLUMN public.com_code.extra2 IS '기타2';
COMMENT ON COLUMN public.com_code.extra3 IS '기타3';
COMMENT ON COLUMN public.com_code.extra4 IS '기타4';
COMMENT ON COLUMN public.com_code.extra5 IS '기타5';
COMMENT ON COLUMN public.com_code.extra6 IS '기타6';
COMMENT ON COLUMN public.com_code.extra7 IS '기타7';
COMMENT ON COLUMN public.com_code.extra8 IS '기타8';
COMMENT ON COLUMN public.com_code.extra9 IS '기타9';
COMMENT ON COLUMN public.com_code.extra10 IS '기타10';
COMMENT ON COLUMN public.com_code.remark IS '비고';
COMMENT ON COLUMN public.com_code.use_yn IS '사용여부(Y/N)';
COMMENT ON COLUMN public.com_code.sort_order IS '정렬순서(코드값과 무관한 표시순서)';
COMMENT ON COLUMN public.com_code.reg_user IS '등록자';
COMMENT ON COLUMN public.com_code.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.com_code.reg_ip IS '등록IP';
COMMENT ON COLUMN public.com_code.upd_user IS '수정자';
COMMENT ON COLUMN public.com_code.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.com_code.upd_ip IS '수정IP';
COMMENT ON COLUMN public.com_code.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_code.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_code.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_code.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_code.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_code.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_code.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_code.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_code.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_code OWNER TO church_owner;
GRANT ALL ON TABLE public.com_code TO church_owner;
