-- DROP TABLE public.com_history;

CREATE TABLE public.com_history (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	history_id bigserial NOT NULL,
	year_label varchar(10) NOT NULL,
	year_no int4 NOT NULL,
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
	CONSTRAINT ck_com_history_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_com_history_year_no CHECK (((year_no >= 1900) AND (year_no <= 3000))),
	CONSTRAINT ck_com_history_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_history_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_history PRIMARY KEY (tenant_id, branch_id, history_id),

	-- UNIQUE
	CONSTRAINT uq_com_history_year_no UNIQUE (tenant_id, branch_id, year_no)
);

CREATE INDEX ix_com_history_year_no ON public.com_history USING btree (year_no DESC, sort_order);
CREATE INDEX idx_com_history_scope_year ON public.com_history (tenant_id, branch_id, year_no DESC, sort_order);

COMMENT ON TABLE public.com_history IS '교회연혁 연도 테이블';

COMMENT ON COLUMN public.com_history.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_history.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_history.history_id IS '이력 식별자';
COMMENT ON COLUMN public.com_history.year_label IS '표시용 연도 (예: 2026년)';
COMMENT ON COLUMN public.com_history.year_no IS '정렬/범위 필터용 연도 (예: 2026)';
COMMENT ON COLUMN public.com_history.use_yn IS '업무 사용 여부(Y/N)';
COMMENT ON COLUMN public.com_history.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.com_history.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.com_history.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.com_history.reg_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.com_history.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.com_history.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.com_history.upd_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.com_history.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_history.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_history.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_history.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_history.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_history.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_history.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_history.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_history.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_history OWNER TO church_owner;
GRANT ALL ON TABLE public.com_history TO church_owner;
