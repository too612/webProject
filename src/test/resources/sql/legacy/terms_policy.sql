-- Legacy schema fixture for testing scoped policy migration.
CREATE TABLE public.terms_policy (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    terms_id bigserial NOT NULL,
    terms_type varchar(30) NOT NULL,
    terms_version varchar(50) NOT NULL,
    title varchar(200) NOT NULL,
    "content" text NOT NULL,
    is_required boolean NOT NULL DEFAULT false,
    is_active boolean NOT NULL DEFAULT true,
    effective_from timestamp NOT NULL DEFAULT now(),
    effective_to timestamp NULL,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL,
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_terms_policy PRIMARY KEY (tenant_id, branch_id, terms_id),
    CONSTRAINT uq_terms_policy_type_version UNIQUE (tenant_id, branch_id, terms_type, terms_version),
    CONSTRAINT ck_terms_policy_type CHECK (terms_type IN ('TERMS', 'PRIVACY', 'MARKETING')),
    CONSTRAINT ck_terms_policy_created_by CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_terms_policy_updated_by CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_terms_policy_updated_audit CHECK ((updated_by IS NULL) = (updated_at IS NULL)),
    CONSTRAINT ck_terms_policy_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    )
);

CREATE INDEX idx_terms_policy_active ON public.terms_policy (tenant_id, branch_id, terms_type, is_active);
CREATE INDEX idx_terms_policy_effective
    ON public.terms_policy (tenant_id, branch_id, effective_from, effective_to);
CREATE INDEX idx_terms_policy_type_active
    ON public.terms_policy (tenant_id, branch_id, terms_type, is_active);

COMMENT ON TABLE public.terms_policy IS '기존 약관 및 개인정보 정책 버전';
COMMENT ON COLUMN public.terms_policy.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.terms_policy.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.terms_policy.terms_id IS '약관 식별자';
COMMENT ON COLUMN public.terms_policy.terms_type IS '약관 유형';
COMMENT ON COLUMN public.terms_policy.terms_version IS '약관 버전';
COMMENT ON COLUMN public.terms_policy.title IS '제목';
COMMENT ON COLUMN public.terms_policy."content" IS '본문';
COMMENT ON COLUMN public.terms_policy.is_required IS '필수 항목 여부';
COMMENT ON COLUMN public.terms_policy.is_active IS '업무 활성 여부';
COMMENT ON COLUMN public.terms_policy.effective_from IS '효력 시작 시각';
COMMENT ON COLUMN public.terms_policy.effective_to IS '효력 종료 시각';
COMMENT ON COLUMN public.terms_policy.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.terms_policy.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.terms_policy.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.terms_policy.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.terms_policy.created_at IS '등록 시각';
COMMENT ON COLUMN public.terms_policy.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.terms_policy.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.terms_policy.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.terms_policy.updated_ip IS '최종 수정 요청 IP 주소';
