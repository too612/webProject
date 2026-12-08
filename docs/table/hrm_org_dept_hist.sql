-- DROP TABLE public.hrm_org_dept_hist;

CREATE TABLE public.hrm_org_dept_hist (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	dept_hist_key bpchar(80) DEFAULT encode(gen_random_bytes(40), 'hex'::text) NOT NULL,
	reorg_key bpchar(80) NOT NULL,
	org_dept_key bpchar(80) NULL,
	chg_dept_key bpchar(80) NULL,
	org_dept_cd varchar(30) NOT NULL,
	org_dept_level int4 NOT NULL,
	chg_dept_cd varchar(30) NOT NULL,
	chg_dept_level int4 NOT NULL,
	change_type_cd varchar(20) NOT NULL,
	change_note text NULL,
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
	CONSTRAINT ck_hrm_org_dept_hist_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_hrm_org_dept_hist_chg_level CHECK ((chg_dept_level > 0)),
	CONSTRAINT ck_hrm_org_dept_hist_key_hex CHECK ((dept_hist_key ~ '^[0-9a-f]{80}$'::text)),
	CONSTRAINT ck_hrm_org_dept_hist_org_level CHECK ((org_dept_level > 0)),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_org_dept_hist PRIMARY KEY (tenant_id, branch_id, dept_hist_key)
);

CREATE INDEX ix_hrm_org_dept_hist_chg_dept_cd ON public.hrm_org_dept_hist USING btree (chg_dept_cd, chg_dept_level);
CREATE INDEX ix_hrm_org_dept_hist_org_dept_cd ON public.hrm_org_dept_hist USING btree (org_dept_cd, org_dept_level);
CREATE INDEX ix_hrm_org_dept_hist_reorg_key ON public.hrm_org_dept_hist USING btree (reorg_key, change_type_cd, reg_dtm DESC);

ALTER TABLE public.hrm_org_dept_hist ADD CONSTRAINT fk_hrm_org_dept_hist_chg_dept_key FOREIGN KEY (tenant_id, branch_id, chg_dept_key) REFERENCES public.hrm_org_dept(tenant_id, branch_id, dept_key) DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE public.hrm_org_dept_hist ADD CONSTRAINT fk_hrm_org_dept_hist_org_dept_key FOREIGN KEY (tenant_id, branch_id, org_dept_key) REFERENCES public.hrm_org_dept(tenant_id, branch_id, dept_key) DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE public.hrm_org_dept_hist ADD CONSTRAINT fk_hrm_org_dept_hist_reorg_key FOREIGN KEY (tenant_id, branch_id, reorg_key) REFERENCES public.hrm_org_reorg(tenant_id, branch_id, reorg_key) DEFERRABLE INITIALLY DEFERRED;

COMMENT ON TABLE public.hrm_org_dept_hist IS '부서 변경 이력 테이블';

COMMENT ON COLUMN public.hrm_org_dept_hist.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_org_dept_hist.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_org_dept_hist.dept_hist_key IS '부서이력 내부키(40byte 난수 HEX 80자리)';
COMMENT ON COLUMN public.hrm_org_dept_hist.reorg_key IS '조직개편 헤더키';
COMMENT ON COLUMN public.hrm_org_dept_hist.org_dept_key IS '원부서 내부키';
COMMENT ON COLUMN public.hrm_org_dept_hist.chg_dept_key IS '변경부서 내부키';
COMMENT ON COLUMN public.hrm_org_dept_hist.org_dept_cd IS '원부서코드';
COMMENT ON COLUMN public.hrm_org_dept_hist.org_dept_level IS '원부서레벨';
COMMENT ON COLUMN public.hrm_org_dept_hist.chg_dept_cd IS '변경부서코드';
COMMENT ON COLUMN public.hrm_org_dept_hist.chg_dept_level IS '변경부서레벨';
COMMENT ON COLUMN public.hrm_org_dept_hist.change_type_cd IS '변경구분코드';
COMMENT ON COLUMN public.hrm_org_dept_hist.change_note IS '변경 비고';
COMMENT ON COLUMN public.hrm_org_dept_hist.reg_user IS '등록자';
COMMENT ON COLUMN public.hrm_org_dept_hist.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.hrm_org_dept_hist.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.hrm_org_dept_hist.upd_user IS '수정자';
COMMENT ON COLUMN public.hrm_org_dept_hist.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.hrm_org_dept_hist.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.hrm_org_dept_hist.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_org_dept_hist.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_org_dept_hist.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept_hist.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept_hist.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_org_dept_hist.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_org_dept_hist.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept_hist.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_org_dept_hist.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_org_dept_hist OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_org_dept_hist TO church_owner;
