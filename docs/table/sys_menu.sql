-- DROP TABLE public.sys_menu;

CREATE TABLE public.sys_menu (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	menu_id varchar NOT NULL,
	menu_nm varchar NOT NULL,
	menu_summary varchar(1000) NULL,
	up_menu_id varchar NULL,
	"path" varchar NULL,
	param varchar NULL,
	order_no varchar NULL,
	"level" varchar NULL,
	menu_image_path varchar NULL,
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
	CONSTRAINT ck_sys_menu_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_menu_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_menu PRIMARY KEY (tenant_id, branch_id, menu_id)
);

CREATE INDEX sys_menu_menu_id_idx ON public.sys_menu USING btree (menu_id);
CREATE INDEX idx_sys_menu_parent ON public.sys_menu (tenant_id, branch_id, up_menu_id);

COMMENT ON TABLE public.sys_menu IS '시스템 메뉴 기본 정보 및 메뉴별 화면 메타데이터';

COMMENT ON COLUMN public.sys_menu.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_menu.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_menu.menu_id IS '메뉴 식별자';
COMMENT ON COLUMN public.sys_menu.menu_nm IS '메뉴명';
COMMENT ON COLUMN public.sys_menu.menu_summary IS '메뉴 화면에 표시할 요약 설명';
COMMENT ON COLUMN public.sys_menu.up_menu_id IS '상위 메뉴 식별자';
COMMENT ON COLUMN public.sys_menu."path" IS '메뉴 라우팅 경로';
COMMENT ON COLUMN public.sys_menu.param IS '동일 경로 메뉴 구분 및 화면 기본 설정 파라미터';
COMMENT ON COLUMN public.sys_menu.order_no IS '동일 레벨 내 정렬 순서';
COMMENT ON COLUMN public.sys_menu."level" IS '메뉴 계층 레벨';
COMMENT ON COLUMN public.sys_menu.menu_image_path IS '메뉴 대표 이미지 경로';
COMMENT ON COLUMN public.sys_menu.reg_user IS '등록자';
COMMENT ON COLUMN public.sys_menu.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.sys_menu.reg_ip IS '등록 IP';
COMMENT ON COLUMN public.sys_menu.upd_user IS '수정자';
COMMENT ON COLUMN public.sys_menu.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.sys_menu.upd_ip IS '수정 IP';
COMMENT ON COLUMN public.sys_menu.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_menu.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_menu.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_menu.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_menu.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_menu.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_menu.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_menu.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_menu.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_menu OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_menu TO church_owner;
