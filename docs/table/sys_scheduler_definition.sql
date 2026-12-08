-- DROP TABLE public.sys_scheduler_definition;

CREATE TABLE public.sys_scheduler_definition (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    job_code varchar(50) NOT NULL,
    job_name varchar(100) NOT NULL,
    description varchar(500) NULL,
    cron_expression varchar(100) NOT NULL,
    zone_id varchar(50) NOT NULL,
    business_code varchar(50) NULL,
    is_enabled boolean NOT NULL DEFAULT false,
    run_on_startup boolean NOT NULL DEFAULT false,
    catchup_enabled boolean NOT NULL DEFAULT false,
    lock_timeout_seconds integer NOT NULL,
    lock_owner varchar(150) NULL,
    locked_at timestamptz NULL,
    lock_until timestamptz NULL,
    last_started_at timestamptz NULL,
    last_finished_at timestamptz NULL,
    last_success_at timestamptz NULL,
    last_status varchar(20) NULL,
    last_message varchar(4000) NULL,
    is_active boolean NOT NULL DEFAULT true,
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
    CONSTRAINT ck_sys_scheduler_definition_code CHECK (job_code ~ '^[A-Z][A-Z0-9_]{1,49}$'),
    CONSTRAINT ck_sys_scheduler_definition_business CHECK (
        business_code IS NULL OR business_code ~ '^[A-Z][A-Z0-9_]{1,49}$'),
    CONSTRAINT ck_sys_scheduler_definition_timeout CHECK (lock_timeout_seconds BETWEEN 60 AND 86400),
    CONSTRAINT ck_sys_scheduler_definition_status CHECK (
        last_status IS NULL OR last_status IN ('RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED')),
    CONSTRAINT ck_sys_scheduler_definition_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_scheduler_definition_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_scheduler_definition PRIMARY KEY (tenant_id, branch_id, job_code)
);

COMMENT ON TABLE public.sys_scheduler_definition IS '기관·사업장별 스케줄 작업 정의; 기존 sys_scheduler_job 병행 보존';

COMMENT ON COLUMN public.sys_scheduler_definition.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_definition.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_definition.job_code IS '작업 코드';
COMMENT ON COLUMN public.sys_scheduler_definition.job_name IS '작업 이름';
COMMENT ON COLUMN public.sys_scheduler_definition.description IS '설명';
COMMENT ON COLUMN public.sys_scheduler_definition.cron_expression IS '크론 표현식';
COMMENT ON COLUMN public.sys_scheduler_definition.zone_id IS '시간대 식별자';
COMMENT ON COLUMN public.sys_scheduler_definition.business_code IS '업무 코드';
COMMENT ON COLUMN public.sys_scheduler_definition.is_enabled IS '사용 허용 여부';
COMMENT ON COLUMN public.sys_scheduler_definition.run_on_startup IS '시작 시 실행 여부';
COMMENT ON COLUMN public.sys_scheduler_definition.catchup_enabled IS '누락 실행 보정 여부';
COMMENT ON COLUMN public.sys_scheduler_definition.lock_timeout_seconds IS '잠금 제한 초';
COMMENT ON COLUMN public.sys_scheduler_definition.lock_owner IS '잠금 소유자';
COMMENT ON COLUMN public.sys_scheduler_definition.locked_at IS '잠금 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.lock_until IS '잠금 만료 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.last_started_at IS '마지막 시작 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.last_finished_at IS '마지막 종료 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.last_success_at IS '마지막 성공 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.last_status IS '최종 상태';
COMMENT ON COLUMN public.sys_scheduler_definition.last_message IS '최종 메시지';
COMMENT ON COLUMN public.sys_scheduler_definition.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_scheduler_definition.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_definition.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_definition.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_definition.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_definition.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_definition.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_definition.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_definition OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_definition TO church_owner;
