-- DROP TABLE public.sys_user_role;

CREATE TABLE public.sys_user_role (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	user_id varchar(20) NOT NULL,
	role_id varchar(30) NOT NULL,
	is_primary bool DEFAULT true NOT NULL,
	is_active bool DEFAULT true NOT NULL,
	reg_user varchar(50) NOT NULL,
	reg_dtm timestamptz DEFAULT CURRENT_TIMESTAMP NOT NULL,
	reg_ip inet NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
	upd_ip inet NULL,
	is_deleted boolean NOT NULL DEFAULT false,
	deleted_at timestamptz NULL,
	deleted_by varchar(100) NULL,
	created_by varchar(100) GENERATED ALWAYS AS (reg_user::varchar(100)) STORED NOT NULL,
	created_at timestamptz GENERATED ALWAYS AS (reg_dtm) STORED NOT NULL,
	created_ip inet GENERATED ALWAYS AS (reg_ip) STORED,
	updated_by varchar(100) GENERATED ALWAYS AS (upd_user::varchar(100)) STORED,
	updated_at timestamptz GENERATED ALWAYS AS (upd_dtm) STORED,
	updated_ip inet GENERATED ALWAYS AS (upd_ip) STORED,

	-- CHECK
	CONSTRAINT ck_sys_user_role_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_user_role_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_user_role PRIMARY KEY (tenant_id, branch_id, user_id, role_id),

	-- FOREIGN KEY
	CONSTRAINT fk_sys_user_role_role FOREIGN KEY (tenant_id, branch_id, role_id)
		REFERENCES public.sys_role (tenant_id, branch_id, role_id),
	CONSTRAINT fk_sys_user_role_user_id FOREIGN KEY (tenant_id, branch_id, user_id)
		REFERENCES public.sys_user (tenant_id, branch_id, user_id)
);

CREATE INDEX ix_sys_user_role_role ON public.sys_user_role USING btree (tenant_id, branch_id, role_id, is_active);

COMMENT ON TABLE public.sys_user_role IS '사용자-권한 매핑';

COMMENT ON COLUMN public.sys_user_role.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_user_role.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_user_role.user_id IS '사용자 식별자';
COMMENT ON COLUMN public.sys_user_role.role_id IS '권한 식별자';
COMMENT ON COLUMN public.sys_user_role.is_primary IS '대표 권한 여부';
COMMENT ON COLUMN public.sys_user_role.is_active IS '사용 여부';
COMMENT ON COLUMN public.sys_user_role.reg_user IS '등록자';
COMMENT ON COLUMN public.sys_user_role.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.sys_user_role.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.sys_user_role.upd_user IS '수정자';
COMMENT ON COLUMN public.sys_user_role.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.sys_user_role.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.sys_user_role.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_user_role.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_user_role.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_user_role.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_user_role.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_user_role.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_user_role.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_user_role OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_user_role TO church_owner;
