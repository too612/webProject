-- Legacy schema fixture for testing scoped consent migration.
CREATE TABLE public.user_terms_consent (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    consent_id bigserial NOT NULL,
    user_seq bigint NOT NULL,
    terms_type varchar(30) NOT NULL,
    terms_version varchar(50) NOT NULL,
    is_required boolean NOT NULL DEFAULT false,
    is_agreed boolean NOT NULL,
    agreed_at timestamp NOT NULL DEFAULT now(),
    consent_source varchar(30) NOT NULL,
    consent_ip varchar(64) NULL,
    user_agent varchar(500) NULL,
    revoked_at timestamp NULL,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL,
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_user_terms_consent PRIMARY KEY (tenant_id, branch_id, consent_id),
    CONSTRAINT fk_user_terms_consent_user FOREIGN KEY (tenant_id, branch_id, user_seq)
        REFERENCES public.users (tenant_id, branch_id, user_seq),
    CONSTRAINT fk_user_terms_consent_policy FOREIGN KEY (tenant_id, branch_id, terms_type, terms_version)
        REFERENCES public.terms_policy (tenant_id, branch_id, terms_type, terms_version),
    CONSTRAINT ck_user_terms_consent_source CHECK (consent_source IN ('SIGNUP', 'MYPAGE')),
    CONSTRAINT ck_user_terms_consent_type CHECK (terms_type IN ('TERMS', 'PRIVACY', 'MARKETING')),
    CONSTRAINT ck_user_terms_consent_created_by CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_user_terms_consent_updated_by CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_user_terms_consent_updated_audit CHECK ((updated_by IS NULL) = (updated_at IS NULL)),
    CONSTRAINT ck_user_terms_consent_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    )
);

CREATE INDEX idx_user_terms_consent_source
    ON public.user_terms_consent (tenant_id, branch_id, consent_source, agreed_at DESC);
CREATE INDEX idx_user_terms_consent_terms
    ON public.user_terms_consent (tenant_id, branch_id, terms_type, terms_version);
CREATE INDEX idx_user_terms_consent_user
    ON public.user_terms_consent (tenant_id, branch_id, user_seq, agreed_at DESC);

COMMENT ON TABLE public.user_terms_consent IS '기존 사용자 약관 동의 및 철회 이력';
COMMENT ON COLUMN public.user_terms_consent.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.user_terms_consent.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.user_terms_consent.consent_id IS '동의 식별자';
COMMENT ON COLUMN public.user_terms_consent.user_seq IS '내부 계정 번호';
COMMENT ON COLUMN public.user_terms_consent.terms_type IS '약관 유형';
COMMENT ON COLUMN public.user_terms_consent.terms_version IS '약관 버전';
COMMENT ON COLUMN public.user_terms_consent.is_required IS '필수 항목 여부';
COMMENT ON COLUMN public.user_terms_consent.is_agreed IS '동의 여부';
COMMENT ON COLUMN public.user_terms_consent.agreed_at IS '동의 시각';
COMMENT ON COLUMN public.user_terms_consent.consent_source IS '동의를 기록한 경로';
COMMENT ON COLUMN public.user_terms_consent.consent_ip IS '동의 당시 요청에 기록된 IP 주소';
COMMENT ON COLUMN public.user_terms_consent.user_agent IS '사용자 에이전트';
COMMENT ON COLUMN public.user_terms_consent.revoked_at IS '동의 철회 시각';
COMMENT ON COLUMN public.user_terms_consent.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.user_terms_consent.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.user_terms_consent.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.user_terms_consent.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.user_terms_consent.created_at IS '등록 시각';
COMMENT ON COLUMN public.user_terms_consent.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.user_terms_consent.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.user_terms_consent.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.user_terms_consent.updated_ip IS '최종 수정 요청 IP 주소';
