-- DROP TABLE public.com_corp;

CREATE TABLE public.com_corp (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	domain_name varchar(253) COLLATE "C" NULL,
	corp_name varchar(100) NOT NULL,
	business_registration_number varchar(20) NOT NULL,
	chief_name varchar(100) NOT NULL,
	chief_image_path varchar(500) NULL,
	phone_number varchar(30) NULL,
	postal_code varchar(10) NULL,
	address_line1 varchar(255) NULL,
	address_line2 varchar(255) NULL,
	introduction text NULL,
	pastor_display_mode varchar(20) NOT NULL DEFAULT 'split-editor-image',
	pastor_profile_deleted boolean NOT NULL DEFAULT false,
	is_active bool DEFAULT true NOT NULL,
	photo_path varchar NULL,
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
	CONSTRAINT ck_com_corp_domain_name CHECK (
		domain_name IS NULL OR (
			domain_name = lower(domain_name)
			AND domain_name ~ '^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$'
		)
	),
	CONSTRAINT ck_com_corp_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_corp_pastor_display_mode CHECK (
		pastor_display_mode IN ('single-image', 'split-editor-image')
	),
	CONSTRAINT ck_com_corp_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_corp PRIMARY KEY (tenant_id, branch_id),

	-- UNIQUE
	CONSTRAINT com_corp_business_registration_number_key UNIQUE (business_registration_number),
	CONSTRAINT uq_com_corp_domain_name UNIQUE (domain_name)
);

CREATE INDEX idx_com_corp_active_not_deleted ON public.com_corp USING btree (is_active, is_deleted);
CREATE INDEX idx_com_corp_name ON public.com_corp USING btree (corp_name);
CREATE INDEX idx_com_corp_scope_active ON public.com_corp (tenant_id, branch_id, is_active)
	WHERE NOT is_deleted;

COMMENT ON TABLE public.com_corp IS '기존 기관 소개와 사업자등록 정보';

COMMENT ON COLUMN public.com_corp.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_corp.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_corp.domain_name IS '기관·사업장 매핑에 사용하는 소문자 ASCII 도메인';
COMMENT ON COLUMN public.com_corp.corp_name IS '기관 이름';
COMMENT ON COLUMN public.com_corp.business_registration_number IS '업무 등록 번호';
COMMENT ON COLUMN public.com_corp.chief_name IS '대표자 이름';
COMMENT ON COLUMN public.com_corp.chief_image_path IS '대표자 이미지 경로';
COMMENT ON COLUMN public.com_corp.phone_number IS '전화번호 번호';
COMMENT ON COLUMN public.com_corp.postal_code IS '우편 코드';
COMMENT ON COLUMN public.com_corp.address_line1 IS '기본 주소';
COMMENT ON COLUMN public.com_corp.address_line2 IS '상세 주소';
COMMENT ON COLUMN public.com_corp.introduction IS '소개';
COMMENT ON COLUMN public.com_corp.pastor_display_mode IS '목회자 소개 노출 방식';
COMMENT ON COLUMN public.com_corp.pastor_profile_deleted IS '목회자 소개 삭제 여부 (기관 상태와 별도)';
COMMENT ON COLUMN public.com_corp.is_active IS '기관 프로필 활성 여부';
COMMENT ON COLUMN public.com_corp.photo_path IS '사진 경로';
COMMENT ON COLUMN public.com_corp.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_corp.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_corp.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_corp.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_corp.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_corp.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_corp.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_corp.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_corp.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_corp OWNER TO church_owner;
GRANT ALL ON TABLE public.com_corp TO church_owner;
