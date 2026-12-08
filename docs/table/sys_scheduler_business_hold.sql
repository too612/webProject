-- DROP TABLE public.sys_scheduler_business_hold;

CREATE TABLE public.sys_scheduler_business_hold (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	hold_id bigserial NOT NULL,
	business_code varchar(50) NOT NULL,
	hold_start_at timestamptz NOT NULL,
	hold_end_at timestamptz NOT NULL,
	reason varchar(500) NULL,
	is_active bool DEFAULT true NOT NULL,
	reg_user varchar(50) DEFAULT 'SYSTEM'::character varying NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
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
	CONSTRAINT ck_sys_scheduler_business_hold_code CHECK (((business_code)::text ~ '^[A-Z][A-Z0-9_]{1,49}$'::text)),
	CONSTRAINT ck_sys_scheduler_business_hold_range CHECK ((hold_end_at > hold_start_at)),
	CONSTRAINT ck_sys_scheduler_business_hold_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_scheduler_business_hold_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_scheduler_business_hold PRIMARY KEY (tenant_id, branch_id, hold_id)
);

CREATE INDEX ix_sys_scheduler_business_hold_range ON public.sys_scheduler_business_hold USING btree (business_code, hold_start_at, hold_end_at) WHERE ((is_active = true) AND (is_deleted = false));
CREATE INDEX idx_sys_scheduler_business_hold_scope_range
	ON public.sys_scheduler_business_hold (tenant_id, branch_id, business_code, hold_start_at, hold_end_at)
	WHERE is_active AND NOT is_deleted;

COMMENT ON TABLE public.sys_scheduler_business_hold IS '업무 보류 기간 (자동 스케줄 + 수동 즉시 반영 모두 차단)';

COMMENT ON COLUMN public.sys_scheduler_business_hold.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_business_hold.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_business_hold.hold_id IS '보류 식별자';
COMMENT ON COLUMN public.sys_scheduler_business_hold.business_code IS '업무 코드';
COMMENT ON COLUMN public.sys_scheduler_business_hold.hold_start_at IS '보류 시작 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.hold_end_at IS '보류 종료 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.reason IS '사유';
COMMENT ON COLUMN public.sys_scheduler_business_hold.is_active IS '업무 보류 활성 여부';
COMMENT ON COLUMN public.sys_scheduler_business_hold.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_business_hold.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_business_hold.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_business_hold.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_business_hold.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_business_hold.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_business_hold.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_business_hold.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_business_hold.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_business_hold OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_business_hold TO church_owner;
