-- DROP TABLE public.sys_scheduler_job;

CREATE TABLE public.sys_scheduler_job (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	job_code varchar(50) NOT NULL,
	job_name varchar(100) NOT NULL,
	description varchar(500) NULL,
	cron_expression varchar(100) NOT NULL,
	zone_id varchar(50) DEFAULT 'Asia/Seoul'::character varying NOT NULL,
	business_code varchar(50) NULL,
	is_enabled bool DEFAULT false NOT NULL,
	run_on_startup bool DEFAULT false NOT NULL,
	catchup_enabled bool DEFAULT false NOT NULL,
	lock_timeout_seconds int4 DEFAULT 3600 NOT NULL,
	lock_owner varchar(150) NULL,
	locked_at timestamptz NULL,
	lock_until timestamptz NULL,
	last_started_at timestamptz NULL,
	last_finished_at timestamptz NULL,
	last_success_at timestamptz NULL,
	last_status varchar(20) NULL,
	last_message varchar(4000) NULL,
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
	CONSTRAINT ck_sys_scheduler_job_business_code CHECK (((business_code IS NULL) OR ((business_code)::text ~ '^[A-Z][A-Z0-9_]{1,49}$'::text))),
	CONSTRAINT ck_sys_scheduler_job_code CHECK (((job_code)::text ~ '^[A-Z][A-Z0-9_]{1,49}$'::text)),
	CONSTRAINT ck_sys_scheduler_job_last_status CHECK (((last_status IS NULL) OR ((last_status)::text = ANY ((ARRAY['RUNNING'::character varying, 'SUCCESS'::character varying, 'FAILED'::character varying, 'SKIPPED'::character varying])::text[])))),
	CONSTRAINT ck_sys_scheduler_job_lock_timeout CHECK (((lock_timeout_seconds >= 60) AND (lock_timeout_seconds <= 86400))),
	CONSTRAINT ck_sys_scheduler_job_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_sys_scheduler_job_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_sys_scheduler_job PRIMARY KEY (tenant_id, branch_id, job_code)
);

COMMENT ON TABLE public.sys_scheduler_job IS 'DB 기반 스케줄 작업 정의 (job_code는 SchedulerJob 구현체 코드와 일치해야 실행됨)';

COMMENT ON COLUMN public.sys_scheduler_job.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_job.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_job.job_code IS '작업 코드';
COMMENT ON COLUMN public.sys_scheduler_job.job_name IS '작업 이름';
COMMENT ON COLUMN public.sys_scheduler_job.description IS '설명';
COMMENT ON COLUMN public.sys_scheduler_job.cron_expression IS '크론 표현식';
COMMENT ON COLUMN public.sys_scheduler_job.zone_id IS '시간대 식별자';
COMMENT ON COLUMN public.sys_scheduler_job.business_code IS '업무 코드';
COMMENT ON COLUMN public.sys_scheduler_job.is_enabled IS '작업 실행 허용 여부';
COMMENT ON COLUMN public.sys_scheduler_job.run_on_startup IS '스케줄러 시작 시 작업 실행 여부';
COMMENT ON COLUMN public.sys_scheduler_job.catchup_enabled IS '누락 실행 보정 여부';
COMMENT ON COLUMN public.sys_scheduler_job.lock_timeout_seconds IS '잠금 제한 초';
COMMENT ON COLUMN public.sys_scheduler_job.lock_owner IS '잠금 소유자';
COMMENT ON COLUMN public.sys_scheduler_job.locked_at IS '잠금 시각';
COMMENT ON COLUMN public.sys_scheduler_job.lock_until IS '잠금 만료 시각';
COMMENT ON COLUMN public.sys_scheduler_job.last_started_at IS '마지막 시작 시각';
COMMENT ON COLUMN public.sys_scheduler_job.last_finished_at IS '마지막 종료 시각';
COMMENT ON COLUMN public.sys_scheduler_job.last_success_at IS '마지막 성공 시각';
COMMENT ON COLUMN public.sys_scheduler_job.last_status IS '최종 상태';
COMMENT ON COLUMN public.sys_scheduler_job.last_message IS '최종 메시지';
COMMENT ON COLUMN public.sys_scheduler_job.is_active IS '작업 정의 활성 여부';
COMMENT ON COLUMN public.sys_scheduler_job.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_job.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.sys_scheduler_job.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.sys_scheduler_job.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_job.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_job.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_job.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_job.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_job.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_job.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_job.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_job.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_job.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_job OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_job TO church_owner;
