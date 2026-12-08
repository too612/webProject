-- DROP TABLE public.hrm_org_dept;

CREATE TABLE public.hrm_org_dept (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	dept_key bpchar(80) DEFAULT encode(gen_random_bytes(40), 'hex'::text) NOT NULL,
	reorg_key bpchar(80) NOT NULL,
	dept_cd varchar(30) NOT NULL,
	dept_nm varchar(200) NOT NULL,
	eng_dept_nm varchar(200) NULL,
	parent_dept_key bpchar(80) NULL,
	dept_level int4 DEFAULT 1 NOT NULL,
	change_type_cd varchar(20) NOT NULL,
	chef_emp_no varchar(30) NULL,
	dept_sys_cd varchar(30) NOT NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	remark text NULL,
	reg_user varchar(50) DEFAULT 'SYSTEM'::character varying NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
	reg_ip inet NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
	upd_ip inet NULL,
	ai_profile jsonb DEFAULT '{}'::jsonb NOT NULL,
	extra_attributes jsonb DEFAULT '{}'::jsonb NOT NULL,
	sort_order int4 DEFAULT 1 NOT NULL,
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
	CONSTRAINT ck_hrm_org_dept_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT ck_hrm_org_dept_key_hex CHECK ((dept_key ~ '^[0-9a-f]{80}$'::text)),
	CONSTRAINT ck_hrm_org_dept_level CHECK ((dept_level > 0)),
	CONSTRAINT ck_hrm_org_dept_parent_key_hex CHECK (((parent_dept_key IS NULL) OR (parent_dept_key ~ '^[0-9a-f]{80}$'::text))),
	CONSTRAINT ck_hrm_org_dept_sort_order CHECK ((sort_order > 0)),
	CONSTRAINT ck_hrm_org_dept_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_hrm_org_dept PRIMARY KEY (tenant_id, branch_id, dept_key)
);

CREATE INDEX ix_hrm_org_dept_chef_emp_no ON public.hrm_org_dept USING btree (chef_emp_no);
CREATE INDEX ix_hrm_org_dept_dept_nm_trgm ON public.hrm_org_dept USING gin (dept_nm gin_trgm_ops);
CREATE INDEX ix_hrm_org_dept_eng_dept_nm_trgm ON public.hrm_org_dept USING gin (eng_dept_nm gin_trgm_ops);
CREATE INDEX ix_hrm_org_dept_parent_dept_key ON public.hrm_org_dept USING btree (parent_dept_key, dept_level, dept_cd);
CREATE INDEX ix_hrm_org_dept_reorg_key ON public.hrm_org_dept USING btree (reorg_key, dept_level, dept_cd);
CREATE INDEX ix_hrm_org_dept_sibling_order ON public.hrm_org_dept USING btree (reorg_key, parent_dept_key, sort_order, dept_cd);
CREATE UNIQUE INDEX uq_hrm_org_dept_dept_cd ON public.hrm_org_dept USING btree (tenant_id, branch_id, reorg_key, dept_cd);
CREATE UNIQUE INDEX uq_hrm_org_dept_dept_sys_cd ON public.hrm_org_dept USING btree (tenant_id, branch_id, reorg_key, dept_sys_cd);

ALTER TABLE public.hrm_org_dept ADD CONSTRAINT fk_hrm_org_dept_reorg_key FOREIGN KEY (tenant_id, branch_id, reorg_key) REFERENCES public.hrm_org_reorg(tenant_id, branch_id, reorg_key) DEFERRABLE INITIALLY DEFERRED;

COMMENT ON TABLE public.hrm_org_dept IS '부서 마스터 테이블';

COMMENT ON COLUMN public.hrm_org_dept.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.hrm_org_dept.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.hrm_org_dept.dept_key IS '부서 내부키(40byte 난수 HEX 80자리)';
COMMENT ON COLUMN public.hrm_org_dept.reorg_key IS '조직개편 헤더키';
COMMENT ON COLUMN public.hrm_org_dept.dept_cd IS '부서코드(시스템 채번, 사용자 수정 금지, 최상위 부서는 D000000 사용 가능)';
COMMENT ON COLUMN public.hrm_org_dept.dept_nm IS '부서명';
COMMENT ON COLUMN public.hrm_org_dept.eng_dept_nm IS '부서영문명';
COMMENT ON COLUMN public.hrm_org_dept.parent_dept_key IS '상위부서 내부키';
COMMENT ON COLUMN public.hrm_org_dept.dept_level IS '부서레벨';
COMMENT ON COLUMN public.hrm_org_dept.change_type_cd IS '변경구분코드';
COMMENT ON COLUMN public.hrm_org_dept.chef_emp_no IS '부서장 사번';
COMMENT ON COLUMN public.hrm_org_dept.dept_sys_cd IS '원시스템코드';
COMMENT ON COLUMN public.hrm_org_dept.use_yn IS '사용여부(Y/N)';
COMMENT ON COLUMN public.hrm_org_dept.remark IS '비고';
COMMENT ON COLUMN public.hrm_org_dept.reg_user IS '등록자';
COMMENT ON COLUMN public.hrm_org_dept.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.hrm_org_dept.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.hrm_org_dept.upd_user IS '수정자';
COMMENT ON COLUMN public.hrm_org_dept.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.hrm_org_dept.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.hrm_org_dept.ai_profile IS 'AI 활용용 요약/태그/메타';
COMMENT ON COLUMN public.hrm_org_dept.extra_attributes IS '확장 속성(JSONB)';
COMMENT ON COLUMN public.hrm_org_dept.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.hrm_org_dept.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.hrm_org_dept.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.hrm_org_dept.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept.created_at IS '등록 시각';
COMMENT ON COLUMN public.hrm_org_dept.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.hrm_org_dept.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.hrm_org_dept.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.hrm_org_dept.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.hrm_org_dept OWNER TO church_owner;
GRANT ALL ON TABLE public.hrm_org_dept TO church_owner;
