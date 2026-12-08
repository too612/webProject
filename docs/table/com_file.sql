-- DROP TABLE public.com_file;

CREATE TABLE public.com_file (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	file_id bigserial NOT NULL,
	pgm_id varchar(50) NOT NULL,
	ref_id varchar(100) NOT NULL,
	org_file_nm varchar(500) NOT NULL,
	stored_file_nm varchar(500) NOT NULL,
	file_path varchar(1000) NULL,
	relative_path varchar(1000) NULL,
	file_ext varchar(20) NULL,
	mime_type varchar(100) NULL,
	file_size int8 DEFAULT 0 NULL,
	sort_order int4 DEFAULT 0 NULL,
	description varchar(500) NULL,
	uploader_id varchar(100) NULL,
	uploader_ip varchar(50) NULL,
	del_dt timestamp NULL,
	ins_dt timestamp DEFAULT now() NOT NULL,
	ins_id varchar(100) NULL,
	upd_dt timestamp NULL,
	upd_id varchar(100) NULL,
	file_usage varchar(20) DEFAULT 'attachment'::character varying NOT NULL,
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
	CONSTRAINT ck_com_file_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_file_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_file PRIMARY KEY (tenant_id, branch_id, file_id),

	-- UNIQUE
	CONSTRAINT uq_com_file_file_id UNIQUE (file_id)
);

CREATE INDEX idx_com_file_ins_dt ON public.com_file USING btree (ins_dt DESC) WHERE (is_deleted = false);
CREATE INDEX idx_com_file_pgm_ref ON public.com_file USING btree (pgm_id, ref_id) WHERE (is_deleted = false);
CREATE INDEX idx_com_file_pgm_ref_usage ON public.com_file USING btree (pgm_id, ref_id, file_usage);
CREATE INDEX idx_com_file_usage ON public.com_file USING btree (file_usage);
CREATE INDEX idx_com_file_scope_pgm_ref_usage ON public.com_file (tenant_id, branch_id, pgm_id, ref_id, file_usage);

COMMENT ON TABLE public.com_file IS '프로그램과 업무 대상에 연결된 첨부파일 정보';

COMMENT ON COLUMN public.com_file.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_file.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_file.file_id IS '파일 식별자';
COMMENT ON COLUMN public.com_file.pgm_id IS '프로그램 식별자';
COMMENT ON COLUMN public.com_file.ref_id IS '업무 대상 참조';
COMMENT ON COLUMN public.com_file.org_file_nm IS '원본 첨부파일 파일 이름';
COMMENT ON COLUMN public.com_file.stored_file_nm IS '저장된 첨부파일 파일 이름';
COMMENT ON COLUMN public.com_file.file_path IS '파일 경로';
COMMENT ON COLUMN public.com_file.relative_path IS '상대 경로';
COMMENT ON COLUMN public.com_file.file_ext IS '파일 확장자';
COMMENT ON COLUMN public.com_file.mime_type IS '파일 MIME 유형';
COMMENT ON COLUMN public.com_file.file_size IS '첨부파일 크기(바이트)';
COMMENT ON COLUMN public.com_file.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.com_file.description IS '설명';
COMMENT ON COLUMN public.com_file.uploader_id IS '업로드작업자 식별자';
COMMENT ON COLUMN public.com_file.uploader_ip IS '업로드작업자 IP';
COMMENT ON COLUMN public.com_file.del_dt IS '기존 삭제 시각';
COMMENT ON COLUMN public.com_file.ins_dt IS '기존 등록 시각';
COMMENT ON COLUMN public.com_file.ins_id IS '기존 등록 작업자 값';
COMMENT ON COLUMN public.com_file.upd_dt IS '기존 수정 시각';
COMMENT ON COLUMN public.com_file.upd_id IS '기존 수정 작업자 값';
COMMENT ON COLUMN public.com_file.file_usage IS '파일 용도';
COMMENT ON COLUMN public.com_file.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_file.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_file.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_file.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_file.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_file.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_file.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_file.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_file.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_file OWNER TO church_owner;
GRANT ALL ON TABLE public.com_file TO church_owner;
