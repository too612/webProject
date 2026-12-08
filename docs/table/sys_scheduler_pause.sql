-- DROP TABLE public.sys_scheduler_pause;

CREATE TABLE public.sys_scheduler_pause (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	pause_id bigserial NOT NULL,
	job_code varchar(50) NULL,
	pause_start_at timestamptz NOT NULL,
	pause_end_at timestamptz NOT NULL,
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
	CONSTRAINT ck_sys_scheduler_pause_range CHECK ((pause_end_at > pause_start_at)),
	CONSTRAINT ck_sys_scheduler_pause_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_scheduler_pause_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_scheduler_pause PRIMARY KEY (tenant_id, branch_id, pause_id)
);

CREATE INDEX ix_sys_scheduler_pause_job_range ON public.sys_scheduler_pause USING btree (job_code, pause_start_at, pause_end_at) WHERE ((is_active = true) AND (is_deleted = false));
CREATE INDEX idx_sys_scheduler_pause_scope_job ON public.sys_scheduler_pause (tenant_id, branch_id, job_code);
CREATE INDEX idx_sys_scheduler_pause_scope_range
	ON public.sys_scheduler_pause (tenant_id, branch_id, job_code, pause_start_at, pause_end_at)
	WHERE is_active AND NOT is_deleted;

ALTER TABLE public.sys_scheduler_pause ADD CONSTRAINT fk_sys_scheduler_pause_job
	FOREIGN KEY (tenant_id, branch_id, job_code) REFERENCES public.sys_scheduler_job(tenant_id, branch_id, job_code);

COMMENT ON TABLE public.sys_scheduler_pause IS '기존 스케줄 작업 일시중지 기간';

COMMENT ON COLUMN public.sys_scheduler_pause.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_pause.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_pause.pause_id IS '일시중지 식별자';
COMMENT ON COLUMN public.sys_scheduler_pause.job_code IS '작업 코드';
COMMENT ON COLUMN public.sys_scheduler_pause.pause_start_at IS '일시중지 시작 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.pause_end_at IS '일시중지 종료 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.reason IS '사유';
COMMENT ON COLUMN public.sys_scheduler_pause.is_active IS '일시중지 활성 여부';
COMMENT ON COLUMN public.sys_scheduler_pause.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_pause.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_pause.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_pause.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_pause.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_pause.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_pause.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_pause.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_pause.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_pause OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_pause TO church_owner;
