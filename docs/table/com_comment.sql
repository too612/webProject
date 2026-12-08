-- DROP TABLE public.com_comment;

CREATE TABLE public.com_comment (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	comment_id bigserial NOT NULL,
	pgm_id varchar(50) NOT NULL,
	ref_id varchar(100) NOT NULL,
	parent_comment_id int8 NULL,
	writer varchar(100) NULL,
	"content" text NULL,
	secret bpchar(1) DEFAULT 'N'::bpchar NULL,
	"password" varchar(200) NULL,
	spoiler bpchar(1) DEFAULT 'N'::bpchar NULL,
	likes int4 DEFAULT 0 NULL,
	dislikes int4 DEFAULT 0 NULL,
	del_dt timestamp NULL,
	ins_dt timestamp DEFAULT now() NOT NULL,
	ins_id varchar(100) NULL,
	upd_dt timestamp NULL,
	upd_id varchar(100) NULL,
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
	CONSTRAINT ck_com_comment_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_comment_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_comment PRIMARY KEY (tenant_id, branch_id, comment_id),

	-- UNIQUE
	CONSTRAINT uq_com_comment_comment_id UNIQUE (comment_id)
);

CREATE INDEX idx_com_comment_ins_dt ON public.com_comment USING btree (ins_dt DESC) WHERE (is_deleted = false);
CREATE INDEX idx_com_comment_parent ON public.com_comment USING btree (parent_comment_id) WHERE (is_deleted = false);
CREATE INDEX idx_com_comment_pgm_ref ON public.com_comment USING btree (pgm_id, ref_id) WHERE (is_deleted = false);
CREATE INDEX idx_com_comment_scope_parent ON public.com_comment (tenant_id, branch_id, parent_comment_id);
CREATE INDEX idx_com_comment_scope_pgm_ref ON public.com_comment (tenant_id, branch_id, pgm_id, ref_id) WHERE NOT is_deleted;

COMMENT ON TABLE public.com_comment IS '프로그램과 업무 대상에 연결된 댓글';

COMMENT ON COLUMN public.com_comment.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_comment.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_comment.comment_id IS '댓글 식별자';
COMMENT ON COLUMN public.com_comment.pgm_id IS '프로그램 식별자';
COMMENT ON COLUMN public.com_comment.ref_id IS '업무 대상 참조';
COMMENT ON COLUMN public.com_comment.parent_comment_id IS '상위 댓글 식별자';
COMMENT ON COLUMN public.com_comment.writer IS '작성자';
COMMENT ON COLUMN public.com_comment."content" IS '본문';
COMMENT ON COLUMN public.com_comment.secret IS '비공개';
COMMENT ON COLUMN public.com_comment."password" IS '기존 비밀번호 저장 값';
COMMENT ON COLUMN public.com_comment.spoiler IS '스포일러';
COMMENT ON COLUMN public.com_comment.likes IS '좋아요수';
COMMENT ON COLUMN public.com_comment.dislikes IS '싫어요수';
COMMENT ON COLUMN public.com_comment.del_dt IS '기존 삭제 시각';
COMMENT ON COLUMN public.com_comment.ins_dt IS '기존 등록 시각';
COMMENT ON COLUMN public.com_comment.ins_id IS '기존 등록 작업자 값';
COMMENT ON COLUMN public.com_comment.upd_dt IS '기존 수정 시각';
COMMENT ON COLUMN public.com_comment.upd_id IS '기존 수정 작업자 값';
COMMENT ON COLUMN public.com_comment.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_comment.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_comment.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_comment.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_comment.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_comment.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_comment.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_comment.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_comment.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_comment OWNER TO church_owner;
GRANT ALL ON TABLE public.com_comment TO church_owner;
