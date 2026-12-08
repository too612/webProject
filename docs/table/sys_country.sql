-- DROP TABLE public.sys_country;

CREATE TABLE public.sys_country (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    country_code varchar(2) NOT NULL,
    country_name_ko varchar(100) NOT NULL,
    country_name_en varchar(100) NOT NULL,
    flag_emoji char(2) NOT NULL,
    region_code varchar(20) NULL,
    map_latitude numeric(9, 6) NULL,
    map_longitude numeric(10, 6) NULL,
    is_active boolean NOT NULL DEFAULT true,
    sort_order integer NOT NULL DEFAULT 0,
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
    CONSTRAINT ck_sys_country_coordinate_pair CHECK (
        (map_latitude IS NULL AND map_longitude IS NULL)
        OR (map_latitude IS NOT NULL AND map_longitude IS NOT NULL)
    ),
    CONSTRAINT ck_sys_country_latitude CHECK (map_latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_sys_country_longitude CHECK (map_longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_sys_country_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_country_updater CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_sys_country_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_country PRIMARY KEY (tenant_id, branch_id, country_code)
);

CREATE INDEX idx_sys_country_region ON public.sys_country (tenant_id, branch_id, region_code);

COMMENT ON TABLE public.sys_country IS '기관·사업장별 국가코드';

COMMENT ON COLUMN public.sys_country.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_country.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_country.country_code IS '국가 코드';
COMMENT ON COLUMN public.sys_country.country_name_ko IS '한글 국가명';
COMMENT ON COLUMN public.sys_country.country_name_en IS '영문 국가명';
COMMENT ON COLUMN public.sys_country.flag_emoji IS '국가 여부 이모지';
COMMENT ON COLUMN public.sys_country.region_code IS '권역 코드';
COMMENT ON COLUMN public.sys_country.map_latitude IS '지도 표시용 국가 대표 위도';
COMMENT ON COLUMN public.sys_country.map_longitude IS '지도 표시용 국가 대표 경도';
COMMENT ON COLUMN public.sys_country.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_country.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.sys_country.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_country.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_country.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_country.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_country.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_country.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_country.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_country.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_country.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_country OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_country TO church_owner;
