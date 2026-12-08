-- DROP TABLE public.sys_scheduler_suspension;

CREATE TABLE public.sys_scheduler_suspension (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    pause_id bigint NOT NULL,
    job_code varchar(50) NULL,
    pause_start_at timestamptz NOT NULL,
    pause_end_at timestamptz NOT NULL,
    reason varchar(500) NULL,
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
    CONSTRAINT ck_sys_scheduler_suspension_range CHECK (pause_end_at > pause_start_at),
    CONSTRAINT ck_sys_scheduler_suspension_creator CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_sys_scheduler_suspension_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND NOT is_active AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    ),

    -- PRIMARY KEY
    CONSTRAINT pk_sys_scheduler_suspension PRIMARY KEY (tenant_id, branch_id, pause_id),

    -- FOREIGN KEY
    CONSTRAINT fk_sys_scheduler_suspension_job FOREIGN KEY (tenant_id, branch_id, job_code)
        REFERENCES public.sys_scheduler_definition (tenant_id, branch_id, job_code)
);

CREATE INDEX idx_sys_scheduler_suspension_range
    ON public.sys_scheduler_suspension (tenant_id, branch_id, job_code, pause_start_at, pause_end_at)
    WHERE is_active AND NOT is_deleted;

COMMENT ON TABLE public.sys_scheduler_suspension IS '사업장별 스케줄 작업 일시중지 기간';

COMMENT ON COLUMN public.sys_scheduler_suspension.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.sys_scheduler_suspension.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.sys_scheduler_suspension.pause_id IS '일시중지 식별자';
COMMENT ON COLUMN public.sys_scheduler_suspension.job_code IS 'NULL은 해당 기관·사업장 내 전체 작업 일시중지; 다른 사업장은 포함하지 않음';
COMMENT ON COLUMN public.sys_scheduler_suspension.pause_start_at IS '일시중지 시작 시각';
COMMENT ON COLUMN public.sys_scheduler_suspension.pause_end_at IS '일시중지 종료 시각';
COMMENT ON COLUMN public.sys_scheduler_suspension.reason IS '사유';
COMMENT ON COLUMN public.sys_scheduler_suspension.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.sys_scheduler_suspension.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.sys_scheduler_suspension.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.sys_scheduler_suspension.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_suspension.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_suspension.created_at IS '등록 시각';
COMMENT ON COLUMN public.sys_scheduler_suspension.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.sys_scheduler_suspension.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.sys_scheduler_suspension.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.sys_scheduler_suspension.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.sys_scheduler_suspension OWNER TO church_owner;
GRANT ALL ON TABLE public.sys_scheduler_suspension TO church_owner;
