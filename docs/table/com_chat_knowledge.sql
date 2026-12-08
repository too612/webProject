-- DROP TABLE public.com_chat_knowledge;

CREATE TABLE public.com_chat_knowledge (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	knowledge_id bigserial NOT NULL,
	intent_code varchar(40) NOT NULL,
	keywords text NOT NULL,
	answer_template text NOT NULL,
	priority int4 DEFAULT 0 NOT NULL,
	menu_path varchar(200) NULL,
	suggestions text NULL,
	remark text NULL,
	use_yn bpchar(1) DEFAULT 'Y'::bpchar NOT NULL,
	sort_order int4 DEFAULT 0 NOT NULL,
	reg_user varchar(50) DEFAULT 'SYSTEM'::character varying NOT NULL,
	reg_dtm timestamptz DEFAULT now() NOT NULL,
	reg_ip inet NULL,
	upd_user varchar(50) NULL,
	upd_dtm timestamptz NULL,
	upd_ip inet NULL,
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
	CONSTRAINT ck_com_chat_knowledge_priority CHECK ((priority >= 0)),
	CONSTRAINT ck_com_chat_knowledge_sort_order CHECK ((sort_order >= 0)),
	CONSTRAINT ck_com_chat_knowledge_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_com_chat_knowledge_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_chat_knowledge_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_chat_knowledge PRIMARY KEY (tenant_id, branch_id, knowledge_id),

	-- UNIQUE
	CONSTRAINT uq_com_chat_knowledge_intent_code UNIQUE (tenant_id, branch_id, intent_code)
);

CREATE INDEX ix_com_chat_knowledge_keywords_trgm ON public.com_chat_knowledge USING gin (keywords gin_trgm_ops);
CREATE INDEX ix_com_chat_knowledge_use_yn ON public.com_chat_knowledge USING btree (use_yn, priority, sort_order);
CREATE INDEX idx_com_chat_knowledge_scope_use ON public.com_chat_knowledge (tenant_id, branch_id, use_yn, priority, sort_order);

COMMENT ON TABLE public.com_chat_knowledge IS '챗봇 지식 베이스 테이블';

COMMENT ON COLUMN public.com_chat_knowledge.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_chat_knowledge.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_chat_knowledge.knowledge_id IS '지식 내부키';
COMMENT ON COLUMN public.com_chat_knowledge.intent_code IS '의도코드(Java Provider 키와 연결)';
COMMENT ON COLUMN public.com_chat_knowledge.keywords IS '매칭 키워드/문구(콤마 구분)';
COMMENT ON COLUMN public.com_chat_knowledge.answer_template IS '답변 템플릿({{slot}} 치환)';
COMMENT ON COLUMN public.com_chat_knowledge.priority IS '매칭 우선순위(낮을수록 우선)';
COMMENT ON COLUMN public.com_chat_knowledge.menu_path IS '관련 메뉴 링크(선택)';
COMMENT ON COLUMN public.com_chat_knowledge.suggestions IS '추천 질문(콤마 구분)';
COMMENT ON COLUMN public.com_chat_knowledge.remark IS '비고';
COMMENT ON COLUMN public.com_chat_knowledge.use_yn IS '사용여부(Y/N)';
COMMENT ON COLUMN public.com_chat_knowledge.sort_order IS '정렬순서';
COMMENT ON COLUMN public.com_chat_knowledge.reg_user IS '등록자';
COMMENT ON COLUMN public.com_chat_knowledge.reg_dtm IS '등록일시';
COMMENT ON COLUMN public.com_chat_knowledge.reg_ip IS '등록IP';
COMMENT ON COLUMN public.com_chat_knowledge.upd_user IS '수정자';
COMMENT ON COLUMN public.com_chat_knowledge.upd_dtm IS '수정일시';
COMMENT ON COLUMN public.com_chat_knowledge.upd_ip IS '수정IP';
COMMENT ON COLUMN public.com_chat_knowledge.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_chat_knowledge.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_chat_knowledge.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_chat_knowledge.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_chat_knowledge.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_chat_knowledge.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_chat_knowledge.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_chat_knowledge.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_chat_knowledge.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_chat_knowledge OWNER TO church_owner;
GRANT ALL ON TABLE public.com_chat_knowledge TO church_owner;
