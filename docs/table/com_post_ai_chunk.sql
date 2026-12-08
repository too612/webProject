-- DROP TABLE public.com_post_ai_chunk;

CREATE TABLE public.com_post_ai_chunk (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	chunk_id bigserial NOT NULL,
	post_id int8 NOT NULL,
	chunk_no int4 NOT NULL,
	chunk_text text NOT NULL,
	token_count_estimated int4 NULL,
	embedding_model varchar(100) NULL,
	embedding_array _float4 NULL,
	metadata_json jsonb NULL,
	legacy_created_at timestamp NULL,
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
	CONSTRAINT ck_com_post_ai_chunk_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_post_ai_chunk_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_post_ai_chunk PRIMARY KEY (tenant_id, branch_id, chunk_id),

	-- UNIQUE
	CONSTRAINT uq_com_post_ai_chunk_id UNIQUE (chunk_id),
	CONSTRAINT uq_official_sermon_ai_chunk UNIQUE (tenant_id, branch_id, post_id, chunk_no),

	-- FOREIGN KEY
	CONSTRAINT fk_com_post_ai_chunk_post FOREIGN KEY (tenant_id, branch_id, post_id)
		REFERENCES public.com_post (tenant_id, branch_id, post_id)
);

CREATE INDEX ix_official_sermon_ai_chunk_sermon ON public.com_post_ai_chunk USING btree (post_id);

COMMENT ON TABLE public.com_post_ai_chunk IS 'AI 검색/요약용 텍스트 청크';

COMMENT ON COLUMN public.com_post_ai_chunk.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_post_ai_chunk.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_post_ai_chunk.chunk_id IS '청크 식별자';
COMMENT ON COLUMN public.com_post_ai_chunk.post_id IS '게시물 식별자';
COMMENT ON COLUMN public.com_post_ai_chunk.chunk_no IS '설교 내 청크 순서';
COMMENT ON COLUMN public.com_post_ai_chunk.chunk_text IS '청크 텍스트';
COMMENT ON COLUMN public.com_post_ai_chunk.token_count_estimated IS '추정 토큰 수';
COMMENT ON COLUMN public.com_post_ai_chunk.embedding_model IS '임베딩 모델';
COMMENT ON COLUMN public.com_post_ai_chunk.embedding_array IS '임베딩 배열(REAL[])';
COMMENT ON COLUMN public.com_post_ai_chunk.metadata_json IS '청크 부가정보(JSON)';
COMMENT ON COLUMN public.com_post_ai_chunk.legacy_created_at IS '기존 등록 시각';
COMMENT ON COLUMN public.com_post_ai_chunk.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_post_ai_chunk.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_post_ai_chunk.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_post_ai_chunk.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_post_ai_chunk.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_post_ai_chunk.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_post_ai_chunk.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_post_ai_chunk.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_post_ai_chunk.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_post_ai_chunk OWNER TO church_owner;
GRANT ALL ON TABLE public.com_post_ai_chunk TO church_owner;
