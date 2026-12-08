-- DROP TABLE public.sys_scheduler_history;

CREATE TABLE public.sys_scheduler_history (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	history_id bigserial NOT NULL,
	job_code varchar(50) NOT NULL,
	trigger_type varchar(20) NOT NULL,
	status varchar(20) NOT NULL,
	scheduled_at timestamptz NULL,
	started_at timestamptz NOT NULL,
	finished_at timestamptz NULL,
	duration_ms int8 NULL,
	processed_count int4 NULL,
	message varchar(4000) NULL,
	error_message varchar(4000) NULL,
	instance_id varchar(150) NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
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
	CONSTRAINT ck_sys_scheduler_history_status CHECK (((status)::text = ANY ((ARRAY['RUNNING'::character varying, 'SUCCESS'::character varying, 'FAILED'::character varying, 'SKIPPED'::character varying])::text[]))),
	CONSTRAINT ck_sys_scheduler_history_trigger CHECK (((trigger_type)::text = ANY ((ARRAY['SCHEDULED'::character varying, 'STARTUP'::character varying, 'CATCHUP'::character varying, 'MANUAL'::character varying])::text[]))),
	CONSTRAINT ck_sys_scheduler_history_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_scheduler_history_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_scheduler_history PRIMARY KEY (tenant_id, branch_id, history_id)
);

CREATE INDEX ix_sys_scheduler_history_job_started ON public.sys_scheduler_history USING btree (job_code, started_at DESC);
CREATE INDEX idx_sys_scheduler_history_scope_job_started
	ON public.sys_scheduler_history (tenant_id, branch_id, job_code, started_at DESC);

ALTER TABLE public.sys_scheduler_history ADD CONSTRAINT fk_sys_scheduler_history_job
	FOREIGN KEY (tenant_id, branch_id, job_code) REFERENCES public.sys_scheduler_job(tenant_id, branch_id, job_code);

COMMENT ON TABLE public.sys_scheduler_history IS '기존 스케줄 작업 실행 이력';

COMMENT ON COLUMN public.sys_scheduler_history.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_history.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_history.history_id IS '이력 식별자';
COMMENT ON COLUMN public.sys_scheduler_history.job_code IS '작업 코드';
COMMENT ON COLUMN public.sys_scheduler_history.trigger_type IS '실행 유형';
COMMENT ON COLUMN public.sys_scheduler_history.status IS '상태';
COMMENT ON COLUMN public.sys_scheduler_history.scheduled_at IS '예약 시각';
COMMENT ON COLUMN public.sys_scheduler_history.started_at IS '시작 시각';
COMMENT ON COLUMN public.sys_scheduler_history.finished_at IS '종료 시각';
COMMENT ON COLUMN public.sys_scheduler_history.duration_ms IS '실행 소요 시간(밀리초)';
COMMENT ON COLUMN public.sys_scheduler_history.processed_count IS '처리 건수';
COMMENT ON COLUMN public.sys_scheduler_history.message IS '메시지';
COMMENT ON COLUMN public.sys_scheduler_history.error_message IS '오류 메시지';
COMMENT ON COLUMN public.sys_scheduler_history.instance_id IS '인스턴스 식별자';
COMMENT ON COLUMN public.sys_scheduler_history.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.sys_scheduler_history.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_history.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_history.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_history.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_history.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_history.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_history.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_history.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_history.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_history OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_history TO church_owner;
