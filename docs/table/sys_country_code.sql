-- DROP TABLE public.sys_country_code;

CREATE TABLE public.sys_country_code (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	country_code varchar(2) NOT NULL,
	country_name_ko varchar(100) NOT NULL,
	country_name_en varchar(100) NOT NULL,
	flag_emoji bpchar(2) NOT NULL,
	region_code varchar(20) NULL,
	map_latitude numeric(9, 6) NULL,
	map_longitude numeric(10, 6) NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	sort_order int4 DEFAULT 0 NOT NULL,
	reg_user varchar(50) NOT NULL,
	reg_dtm timestamp DEFAULT now() NOT NULL,
	reg_user_ip varchar(50) NULL,
	upd_user varchar(50) NOT NULL,
	upd_dtm timestamp DEFAULT now() NOT NULL,
	upd_user_ip varchar(50) NULL,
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
	CONSTRAINT ck_sys_country_code_deletion CHECK ((NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL) OR (is_deleted AND deleted_at IS NOT NULL AND NULLIF(btrim(deleted_by), '') IS NOT NULL)),
	CONSTRAINT chk_country_map_coordinate_pair CHECK ((((map_latitude IS NULL) AND (map_longitude IS NULL)) OR ((map_latitude IS NOT NULL) AND (map_longitude IS NOT NULL)))),
	CONSTRAINT chk_country_map_latitude CHECK (((map_latitude >= ('-90'::integer)::numeric) AND (map_latitude <= (90)::numeric))),
	CONSTRAINT chk_country_map_longitude CHECK (((map_longitude >= ('-180'::integer)::numeric) AND (map_longitude <= (180)::numeric))),
	CONSTRAINT sys_country_code_use_yn_check CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_country_code PRIMARY KEY (tenant_id, branch_id, country_code)
);

CREATE INDEX idx_sys_country_code_reg_dtm ON public.sys_country_code USING btree (reg_dtm);
CREATE INDEX idx_sys_country_code_region_code ON public.sys_country_code USING btree (region_code);
CREATE INDEX idx_sys_country_code_use_yn ON public.sys_country_code USING btree (use_yn);

COMMENT ON TABLE public.sys_country_code IS '국가코드 마스터 (ISO 3166-1 alpha-2)';

COMMENT ON COLUMN public.sys_country_code.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_country_code.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_country_code.country_code IS '국가코드 (ISO 3166-1 alpha-2, 예: KR, US, JP)';
COMMENT ON COLUMN public.sys_country_code.country_name_ko IS '국가명(한글)';
COMMENT ON COLUMN public.sys_country_code.country_name_en IS '국가명(영문)';
COMMENT ON COLUMN public.sys_country_code.flag_emoji IS '국기 이모지 (2글자, 예: 🇰🇷)';
COMMENT ON COLUMN public.sys_country_code.region_code IS '지역코드 (ASIA, AMERICA, EUROPE, AFRICA, OCEANIA, MIDDLE_EAST)';
COMMENT ON COLUMN public.sys_country_code.map_latitude IS '지도 표시용 국가 대표 위도 (WGS84), 실제 파견지 아님';
COMMENT ON COLUMN public.sys_country_code.map_longitude IS '지도 표시용 국가 대표 경도 (WGS84), 실제 파견지 아님';
COMMENT ON COLUMN public.sys_country_code.use_yn IS '사용여부 (Y/N)';
COMMENT ON COLUMN public.sys_country_code.sort_order IS '정렬순서';
COMMENT ON COLUMN public.sys_country_code.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.sys_country_code.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.sys_country_code.reg_user_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.sys_country_code.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.sys_country_code.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.sys_country_code.upd_user_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.sys_country_code.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_country_code.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_country_code.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_country_code.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_country_code.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_country_code.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_country_code.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_country_code.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_country_code.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_country_code OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_country_code TO church_owner;
