-- DROP TABLE public.com_post;

CREATE TABLE public.com_post (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	post_id bigserial NOT NULL,
	post_uuid uuid DEFAULT gen_random_uuid() NOT NULL,
	title varchar(300) NOT NULL,
	content_html text NOT NULL,
	content_text text NOT NULL,
	summary_text text NULL,
	keywords_json jsonb NULL,
	preacher_name varchar(100) NULL,
	scripture_reference varchar(300) NULL,
	sermon_date date NULL,
	worship_type varchar(50) NULL,
	author_id varchar(100) NOT NULL,
	is_secret bool DEFAULT false NOT NULL,
	password_hash varchar(255) NULL,
	view_count int4 DEFAULT 0 NOT NULL,
	status varchar(30) DEFAULT 'PUBLISHED'::character varying NOT NULL,
	ai_language_code varchar(10) DEFAULT 'ko'::character varying NOT NULL,
	ai_ready bool DEFAULT false NOT NULL,
	legacy_created_at timestamp NULL,
	legacy_created_by varchar(100) NULL,
	legacy_updated_at timestamp NULL,
	legacy_updated_by varchar(100) NULL,
	legacy_deleted_at timestamp NULL,
	parent_id int8 NULL,
	group_id int8 NULL,
	"depth" int4 DEFAULT 0 NULL,
	order_no int4 DEFAULT 0 NULL,
	menu_key varchar(50) DEFAULT 'SERMON'::character varying NOT NULL,
	template_code varchar(30) DEFAULT 'DEFAULT'::character varying NOT NULL,
	metadata jsonb DEFAULT '{}'::jsonb NOT NULL,
	is_notice bool DEFAULT false NULL,
	notice_start_dt timestamp NULL,
	notice_end_dt timestamp NULL,
	is_popup bool DEFAULT false NULL,
	popup_start_dt timestamp NULL,
	popup_end_dt timestamp NULL,
	popup_link_url varchar(500) NULL,
	thumbnail_file_id int8 NULL,
	popup_dismiss_option varchar(20) DEFAULT 'DAY'::character varying NULL,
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
	CONSTRAINT ck_com_post_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_post_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_post PRIMARY KEY (tenant_id, branch_id, post_id),

	-- UNIQUE
	CONSTRAINT uq_com_post_post_id UNIQUE (post_id),
	CONSTRAINT uq_official_sermon_uid UNIQUE (post_uuid)
);

CREATE INDEX idx_official_sermon_group ON public.com_post USING btree (group_id, order_no);
CREATE INDEX idx_post_is_notice ON public.com_post USING btree (is_notice) WHERE ((is_deleted = false) AND (is_notice = true));
CREATE INDEX idx_post_menu_key ON public.com_post USING btree (menu_key) WHERE (is_deleted = false);
CREATE INDEX idx_post_metadata_gin ON public.com_post USING gin (metadata jsonb_path_ops);
CREATE INDEX idx_post_popup_dates ON public.com_post USING btree (popup_start_dt, popup_end_dt) WHERE ((is_deleted = false) AND (is_popup = true));
CREATE INDEX idx_post_template ON public.com_post USING btree (template_code) WHERE (is_deleted = false);
CREATE INDEX ix_official_sermon_author_live ON public.com_post USING btree (author_id) WHERE (is_deleted = false);
CREATE INDEX ix_official_sermon_content_text_trgm ON public.com_post USING gin (content_text gin_trgm_ops);
CREATE INDEX ix_official_sermon_date ON public.com_post USING btree (sermon_date DESC);
CREATE INDEX ix_official_sermon_status_live ON public.com_post USING btree (status) WHERE (is_deleted = false);
CREATE INDEX ix_official_sermon_title_trgm ON public.com_post USING gin (title gin_trgm_ops);
CREATE INDEX idx_com_post_scope_menu ON public.com_post (tenant_id, branch_id, menu_key) WHERE NOT is_deleted;

COMMENT ON TABLE public.com_post IS '설교 게시물 메인 테이블';

COMMENT ON COLUMN public.com_post.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_post.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_post.post_id IS '내부 PK';
COMMENT ON COLUMN public.com_post.post_uuid IS '외부 노출/연동용 UUID';
COMMENT ON COLUMN public.com_post.title IS '설교 제목';
COMMENT ON COLUMN public.com_post.content_html IS '에디터 원본 HTML';
COMMENT ON COLUMN public.com_post.content_text IS 'AI/검색용 정규화 텍스트';
COMMENT ON COLUMN public.com_post.summary_text IS 'AI 요약';
COMMENT ON COLUMN public.com_post.keywords_json IS 'AI 키워드/토픽(JSON)';
COMMENT ON COLUMN public.com_post.preacher_name IS '설교자';
COMMENT ON COLUMN public.com_post.scripture_reference IS '성경 본문';
COMMENT ON COLUMN public.com_post.sermon_date IS '설교 일자';
COMMENT ON COLUMN public.com_post.worship_type IS '예배 구분';
COMMENT ON COLUMN public.com_post.author_id IS '작성자 식별자';
COMMENT ON COLUMN public.com_post.is_secret IS '비밀글 여부';
COMMENT ON COLUMN public.com_post.password_hash IS '비밀번호 해시';
COMMENT ON COLUMN public.com_post.view_count IS '조회수';
COMMENT ON COLUMN public.com_post.status IS '게시 상태(DRAFT/PUBLISHED/ARCHIVED)';
COMMENT ON COLUMN public.com_post.ai_language_code IS '언어 코드';
COMMENT ON COLUMN public.com_post.ai_ready IS 'AI 처리 준비 완료 여부';
COMMENT ON COLUMN public.com_post.legacy_created_at IS '기존 등록 시각';
COMMENT ON COLUMN public.com_post.legacy_created_by IS '기존 등록 작업자';
COMMENT ON COLUMN public.com_post.legacy_updated_at IS '기존 수정 시각';
COMMENT ON COLUMN public.com_post.legacy_updated_by IS '기존 수정 작업자';
COMMENT ON COLUMN public.com_post.legacy_deleted_at IS '기존 삭제 시각';
COMMENT ON COLUMN public.com_post.parent_id IS '상위 식별자';
COMMENT ON COLUMN public.com_post.group_id IS '그룹 식별자';
COMMENT ON COLUMN public.com_post."depth" IS '깊이';
COMMENT ON COLUMN public.com_post.order_no IS '배너/게시글 노출 순서 (드래그 앤 드롭으로 변경 가능)';
COMMENT ON COLUMN public.com_post.menu_key IS '메뉴 구분 (SERMON, NOTICE, GALLERY, BULLETIN, FAQ)';
COMMENT ON COLUMN public.com_post.template_code IS '화면 템플릿 (DEFAULT, NOTICE, GALLERY, SINGLE_IMAGE)';
COMMENT ON COLUMN public.com_post.metadata IS '템플릿별 동적 메타데이터 (설교자, 공지기간, 행사일시 등)';
COMMENT ON COLUMN public.com_post.is_notice IS '공지 표시 여부';
COMMENT ON COLUMN public.com_post.notice_start_dt IS '공지 시작 시각';
COMMENT ON COLUMN public.com_post.notice_end_dt IS '공지 종료 시각';
COMMENT ON COLUMN public.com_post.is_popup IS '팝업 표시 여부';
COMMENT ON COLUMN public.com_post.popup_start_dt IS '팝업 시작 시각';
COMMENT ON COLUMN public.com_post.popup_end_dt IS '팝업 종료 시각';
COMMENT ON COLUMN public.com_post.popup_link_url IS '팝업 링크 URL';
COMMENT ON COLUMN public.com_post.thumbnail_file_id IS '대표 이미지 파일 ID (com_file.file_id)';
COMMENT ON COLUMN public.com_post.popup_dismiss_option IS '팝업 닫기 후 재노출 방지 옵션 (NONE: 항상 노출, HOURS_4: 4시간, DAY: 하루, WEEK: 일주일)';
COMMENT ON COLUMN public.com_post.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_post.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_post.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_post.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_post.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_post.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_post.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_post.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_post.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_post OWNER TO church_owner;
GRANT ALL ON TABLE public.com_post TO church_owner;
