-- DROP TABLE public.com_post_revision;

CREATE TABLE public.com_post_revision (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	revision_id bigserial NOT NULL,
	post_id int8 NOT NULL,
	revision_no int4 NOT NULL,
	title varchar(300) NOT NULL,
	content_html text NOT NULL,
	content_text text NOT NULL,
	change_note varchar(500) NULL,
	revised_at timestamp DEFAULT now() NOT NULL,
	revised_by varchar(100) DEFAULT 'system'::character varying NOT NULL,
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
	CONSTRAINT ck_com_post_revision_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_post_revision_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_post_revision PRIMARY KEY (tenant_id, branch_id, revision_id),

	-- UNIQUE
	CONSTRAINT uq_com_post_revision_id UNIQUE (revision_id),
	CONSTRAINT uq_official_sermon_revision UNIQUE (tenant_id, branch_id, post_id, revision_no),

	-- FOREIGN KEY
	CONSTRAINT fk_com_post_revision_post FOREIGN KEY (tenant_id, branch_id, post_id)
		REFERENCES public.com_post (tenant_id, branch_id, post_id)
);

COMMENT ON TABLE public.com_post_revision IS '설교 수정 이력';

COMMENT ON COLUMN public.com_post_revision.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_post_revision.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_post_revision.revision_id IS '개정 식별자';
COMMENT ON COLUMN public.com_post_revision.post_id IS '게시물 식별자';
COMMENT ON COLUMN public.com_post_revision.revision_no IS '설교별 버전 번호';
COMMENT ON COLUMN public.com_post_revision.title IS '제목';
COMMENT ON COLUMN public.com_post_revision.content_html IS '본문 HTML';
COMMENT ON COLUMN public.com_post_revision.content_text IS '본문 텍스트';
COMMENT ON COLUMN public.com_post_revision.change_note IS '변경 메모';
COMMENT ON COLUMN public.com_post_revision.revised_at IS '개정 시각';
COMMENT ON COLUMN public.com_post_revision.revised_by IS '개정 작업자';
COMMENT ON COLUMN public.com_post_revision.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_post_revision.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_post_revision.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_post_revision.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_post_revision.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_post_revision.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_post_revision.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_post_revision.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_post_revision.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_post_revision OWNER TO church_owner;
GRANT ALL ON TABLE public.com_post_revision TO church_owner;
