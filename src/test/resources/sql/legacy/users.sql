-- Legacy schema fixture for testing scoped account migration.
CREATE TABLE public.users (
    tenant_id bigint NOT NULL,
    branch_id bigint NOT NULL,
    user_seq bigserial NOT NULL,
    user_id varchar(20) NOT NULL,
    "password" varchar(255) NOT NULL,
    user_name varchar(50) NOT NULL,
    email varchar(100) NOT NULL,
    phone varchar(13) NULL,
    birth_date date NULL,
    gender bpchar(1) NULL,
    status bpchar(1) NOT NULL DEFAULT 'A',
    agree_terms boolean NOT NULL DEFAULT false,
    agree_privacy boolean NOT NULL DEFAULT false,
    agree_marketing boolean NULL DEFAULT false,
    ins_dt timestamp NOT NULL DEFAULT now(),
    upt_dt timestamp NOT NULL DEFAULT now(),
    last_login_dt timestamp NULL,
    login_fail_cnt integer NULL DEFAULT 0,
    lock_expire_dt timestamp NULL,
    postal_code varchar(10) NULL,
    address_line1 varchar(255) NULL,
    address_line2 varchar(255) NULL,
    is_deleted boolean NOT NULL DEFAULT false,
    deleted_at timestamptz NULL,
    deleted_by varchar(100) NULL,
    created_by varchar(100) NOT NULL,
    created_at timestamptz NOT NULL,
    created_ip inet NULL,
    updated_by varchar(100) NULL,
    updated_at timestamptz NULL,
    updated_ip inet NULL,
    CONSTRAINT pk_users PRIMARY KEY (tenant_id, branch_id, user_seq),
    CONSTRAINT uq_users_user_id UNIQUE (tenant_id, branch_id, user_id),
    CONSTRAINT uq_users_email UNIQUE (tenant_id, branch_id, email),
    CONSTRAINT ck_users_gender CHECK (gender IS NULL OR gender IN ('M', 'F')),
    CONSTRAINT ck_users_status CHECK (status IN ('A', 'I', 'D')),
    CONSTRAINT ck_users_status_deletion CHECK (status <> 'D' OR is_deleted),
    CONSTRAINT ck_users_postal_code CHECK (postal_code IS NULL OR postal_code ~ '^[0-9]{5,10}$'),
    CONSTRAINT ck_users_created_by CHECK (length(trim(created_by)) > 0),
    CONSTRAINT ck_users_updated_by CHECK (updated_by IS NULL OR length(trim(updated_by)) > 0),
    CONSTRAINT ck_users_updated_audit CHECK ((updated_by IS NULL) = (updated_at IS NULL)),
    CONSTRAINT ck_users_deletion CHECK (
        (NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
        OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
    )
);

CREATE INDEX idx_users_email ON public.users (tenant_id, branch_id, email);
CREATE INDEX idx_users_status ON public.users (tenant_id, branch_id, status);
CREATE INDEX idx_users_user_id ON public.users (tenant_id, branch_id, user_id);

COMMENT ON TABLE public.users IS '기관·사업장별 기존 사용자 계정 원본';
COMMENT ON COLUMN public.users.user_seq IS '기관·사업장 내 기존 사용자 식별자';
COMMENT ON COLUMN public.users.user_id IS '로그인용 사용자 ID';
COMMENT ON COLUMN public.users."password" IS '비밀번호 해시';
COMMENT ON COLUMN public.users.ins_dt IS '시간대 없는 기존 가입 시각 원본';
COMMENT ON COLUMN public.users.upt_dt IS '시간대 없는 기존 수정 시각 원본';

COMMENT ON COLUMN public.users.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.users.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.users.user_name IS '사용자 이름';
COMMENT ON COLUMN public.users.email IS '이메일';
COMMENT ON COLUMN public.users.phone IS '전화번호';
COMMENT ON COLUMN public.users.birth_date IS '출생 날짜';
COMMENT ON COLUMN public.users.gender IS '성별';
COMMENT ON COLUMN public.users.status IS '상태';
COMMENT ON COLUMN public.users.agree_terms IS '이용약관 동의 여부';
COMMENT ON COLUMN public.users.agree_privacy IS '개인정보 처리 동의 여부';
COMMENT ON COLUMN public.users.agree_marketing IS '마케팅 수신 동의 여부';
COMMENT ON COLUMN public.users.last_login_dt IS '최종 로그인 시각';
COMMENT ON COLUMN public.users.login_fail_cnt IS '연속 로그인 실패 횟수';
COMMENT ON COLUMN public.users.lock_expire_dt IS '계정 잠금 만료 시각';
COMMENT ON COLUMN public.users.postal_code IS '우편 코드';
COMMENT ON COLUMN public.users.address_line1 IS '기본 주소';
COMMENT ON COLUMN public.users.address_line2 IS '상세 주소';
COMMENT ON COLUMN public.users.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.users.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.users.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.users.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.users.created_at IS '등록 시각';
COMMENT ON COLUMN public.users.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.users.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.users.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.users.updated_ip IS '최종 수정 요청 IP 주소';
