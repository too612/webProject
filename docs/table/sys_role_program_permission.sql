-- DROP TABLE public.sys_role_program_permission;

CREATE TABLE public.sys_role_program_permission (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	role_id varchar(30) NOT NULL,
	program_id varchar(50) NOT NULL,
	can_read bool DEFAULT false NOT NULL,
	can_write bool DEFAULT false NOT NULL,
	can_update bool DEFAULT false NOT NULL,
	can_delete bool DEFAULT false NOT NULL,
	is_open bool DEFAULT true NOT NULL,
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
	CONSTRAINT ck_sys_role_program_permission_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_role_program_permission_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_role_program_permission PRIMARY KEY (tenant_id, branch_id, role_id, program_id),

	-- FOREIGN KEY
	CONSTRAINT fk_sys_role_program_permission_role FOREIGN KEY (tenant_id, branch_id, role_id)
		REFERENCES public.sys_role (tenant_id, branch_id, role_id) ON DELETE CASCADE,
	CONSTRAINT fk_sys_role_program_permission_program FOREIGN KEY (tenant_id, branch_id, program_id)
		REFERENCES public.sys_program (tenant_id, branch_id, program_id) ON DELETE CASCADE
);

CREATE INDEX ix_sys_role_program_permission_program ON public.sys_role_program_permission USING btree (tenant_id, branch_id, program_id, can_read, can_write, can_update, can_delete);

COMMENT ON TABLE public.sys_role_program_permission IS '역할별 프로그램 권한 매핑';

COMMENT ON COLUMN public.sys_role_program_permission.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_role_program_permission.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_role_program_permission.role_id IS '권한 식별자';
COMMENT ON COLUMN public.sys_role_program_permission.program_id IS '프로그램 식별자';
COMMENT ON COLUMN public.sys_role_program_permission.can_read IS '읽기 권한 여부';
COMMENT ON COLUMN public.sys_role_program_permission.can_write IS '쓰기 권한 여부';
COMMENT ON COLUMN public.sys_role_program_permission.can_update IS '수정 권한 여부';
COMMENT ON COLUMN public.sys_role_program_permission.can_delete IS '삭제 권한 여부';
COMMENT ON COLUMN public.sys_role_program_permission.is_open IS '오픈 권한 여부';
COMMENT ON COLUMN public.sys_role_program_permission.reg_user IS '등록자';
COMMENT ON COLUMN public.sys_role_program_permission.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.sys_role_program_permission.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.sys_role_program_permission.upd_user IS '수정자';
COMMENT ON COLUMN public.sys_role_program_permission.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.sys_role_program_permission.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.sys_role_program_permission.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_role_program_permission.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_role_program_permission.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_role_program_permission.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_role_program_permission.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_role_program_permission.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_role_program_permission.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_role_program_permission.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_role_program_permission.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_role_program_permission OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_role_program_permission TO church_owner;
