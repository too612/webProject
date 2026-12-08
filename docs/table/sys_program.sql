-- DROP TABLE public.sys_program;

CREATE TABLE public.sys_program (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	program_id varchar(50) NOT NULL,
	program_name varchar(200) NOT NULL,
	category_code varchar(20) NOT NULL,
	route_path varchar(500) NULL,
	open_status_code varchar(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
	is_active bool DEFAULT true NOT NULL,
	sort_order int4 DEFAULT 0 NOT NULL,
	parent_program_id varchar(50) NULL,
	description text NULL,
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
	CONSTRAINT ck_sys_program_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_program_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_program PRIMARY KEY (tenant_id, branch_id, program_id)
);

CREATE INDEX ix_sys_program_category_active ON public.sys_program USING btree (tenant_id, branch_id, category_code, is_active, sort_order);
CREATE INDEX idx_sys_program_parent ON public.sys_program (tenant_id, branch_id, parent_program_id);

COMMENT ON TABLE public.sys_program IS '프로그램/화면 관리';

COMMENT ON COLUMN public.sys_program.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_program.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_program.program_id IS '프로그램 식별자';
COMMENT ON COLUMN public.sys_program.program_name IS '프로그램명';
COMMENT ON COLUMN public.sys_program.category_code IS '프로그램 분류 코드';
COMMENT ON COLUMN public.sys_program.route_path IS '프로그램 경로';
COMMENT ON COLUMN public.sys_program.open_status_code IS '오픈 상태 코드';
COMMENT ON COLUMN public.sys_program.is_active IS '사용 여부';
COMMENT ON COLUMN public.sys_program.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.sys_program.parent_program_id IS '상위 프로그램 식별자';
COMMENT ON COLUMN public.sys_program.description IS '프로그램 설명';
COMMENT ON COLUMN public.sys_program.reg_user IS '등록자';
COMMENT ON COLUMN public.sys_program.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.sys_program.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.sys_program.upd_user IS '수정자';
COMMENT ON COLUMN public.sys_program.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.sys_program.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.sys_program.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_program.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_program.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_program.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_program.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_program.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_program.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_program.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_program.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_program OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_program TO church_owner;
