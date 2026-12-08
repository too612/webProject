-- DROP TABLE public.sys_role;

CREATE TABLE public.sys_role (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	role_id varchar(30) NOT NULL,
	role_name varchar(100) NOT NULL,
	sort_order int4 DEFAULT 0 NOT NULL,
	is_active bool DEFAULT true NOT NULL,
	description text NULL,
	parent_role_id varchar(30) NULL,
	is_permission_admin boolean NOT NULL DEFAULT false,
	can_assign_children boolean NOT NULL DEFAULT false,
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
	CONSTRAINT ck_sys_role_parent CHECK (parent_role_id IS NULL OR parent_role_id != role_id),
	CONSTRAINT ck_sys_role_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_role_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_role PRIMARY KEY (tenant_id, branch_id, role_id)
);

CREATE INDEX ix_sys_role_active_sort ON public.sys_role USING btree (tenant_id, branch_id, is_active, sort_order);

COMMENT ON TABLE public.sys_role IS '권한 역할 관리';

COMMENT ON COLUMN public.sys_role.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_role.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_role.role_id IS '권한 식별자';
COMMENT ON COLUMN public.sys_role.role_name IS '권한명';
COMMENT ON COLUMN public.sys_role.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.sys_role.is_active IS '사용 여부';
COMMENT ON COLUMN public.sys_role.description IS '권한 설명';
COMMENT ON COLUMN public.sys_role.parent_role_id IS '같은 기관·사업장 내 상위 역할; 권한 상속 없이 표시 및 직계 하위 역할 부여 범위에 사용';
COMMENT ON COLUMN public.sys_role.is_permission_admin IS '현재 기관·사업장 중앙 권한관리 여부; 일반 프로그램 권한은 자동 부여하지 않음';
COMMENT ON COLUMN public.sys_role.can_assign_children IS '직계 하위 비관리자 역할의 신규 사용자 연결 부여 허용 여부';
COMMENT ON COLUMN public.sys_role.reg_user IS '등록자';
COMMENT ON COLUMN public.sys_role.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.sys_role.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.sys_role.upd_user IS '수정자';
COMMENT ON COLUMN public.sys_role.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.sys_role.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.sys_role.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_role.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_role.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_role.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_role.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_role.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_role.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_role.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_role.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_role OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_role TO church_owner;
