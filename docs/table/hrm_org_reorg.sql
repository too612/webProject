-- DROP TABLE public.hrm_org_reorg;

CREATE TABLE public.hrm_org_reorg (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	reorg_key bpchar(80) DEFAULT encode(gen_random_bytes(40), 'hex'::text) NOT NULL,
	reorg_dt date NOT NULL,
	conf_yn bpchar(1) DEFAULT 'N'::bpchar NOT NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	reorg_title varchar(200) NULL,
	remark text NULL,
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
	CONSTRAINT ck_hrm_org_reorg_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_hrm_org_reorg_conf_yn CHECK ((conf_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_hrm_org_reorg_key_hex CHECK ((reorg_key ~ '^[0-9a-f]{80}$'::text)),
	CONSTRAINT ck_hrm_org_reorg_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_org_reorg PRIMARY KEY (tenant_id, branch_id, reorg_key)
);

CREATE INDEX ix_hrm_org_reorg_active_date ON public.hrm_org_reorg USING btree (reorg_dt DESC) WHERE ((conf_yn = 'Y'::bpchar) AND (use_yn = 'Y'::bpchar));
CREATE INDEX ix_hrm_org_reorg_use_yn ON public.hrm_org_reorg USING btree (use_yn, reorg_dt DESC);
CREATE UNIQUE INDEX uq_hrm_org_reorg_reorg_dt ON public.hrm_org_reorg USING btree (tenant_id, branch_id, reorg_dt);

COMMENT ON TABLE public.hrm_org_reorg IS '조직개편 헤더 테이블';

COMMENT ON COLUMN public.hrm_org_reorg.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_org_reorg.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_org_reorg.reorg_key IS '조직개편 내부키(40byte 난수 HEX 80자리)';
COMMENT ON COLUMN public.hrm_org_reorg.reorg_dt IS '조직개편일자';
COMMENT ON COLUMN public.hrm_org_reorg.conf_yn IS '확정여부(Y/N)';
COMMENT ON COLUMN public.hrm_org_reorg.use_yn IS '사용여부(Y/N)';
COMMENT ON COLUMN public.hrm_org_reorg.reorg_title IS '조직개편명 또는 배치명';
COMMENT ON COLUMN public.hrm_org_reorg.remark IS '비고';
COMMENT ON COLUMN public.hrm_org_reorg.reg_user IS '등록자';
COMMENT ON COLUMN public.hrm_org_reorg.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.hrm_org_reorg.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.hrm_org_reorg.upd_user IS '수정자';
COMMENT ON COLUMN public.hrm_org_reorg.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.hrm_org_reorg.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.hrm_org_reorg.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_org_reorg.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_org_reorg.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_reorg.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_reorg.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_org_reorg.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_org_reorg.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_reorg.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_org_reorg.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_org_reorg OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_org_reorg TO church_owner;
