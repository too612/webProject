-- DROP TABLE public.com_history_event;

CREATE TABLE public.com_history_event (
	tenant_id bigint NOT NULL,
	branch_id bigint NOT NULL,
	event_id bigserial NOT NULL,
	history_id int8 NOT NULL,
	event_date varchar(10) NOT NULL,
	description varchar(500) NOT NULL,
	images jsonb DEFAULT '[]'::jsonb NOT NULL,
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
	CONSTRAINT ck_com_history_event_sort_order CHECK ((sort_order >= 0)),
	CONSTRAINT ck_com_history_event_use_yn CHECK ((use_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
	CONSTRAINT ck_com_history_event_creator CHECK (length(trim(created_by)) > 0),
	CONSTRAINT ck_com_history_event_deletion CHECK (
		(NOT is_deleted AND deleted_at IS NULL AND deleted_by IS NULL)
		OR (is_deleted AND deleted_at IS NOT NULL AND deleted_by IS NOT NULL AND length(trim(deleted_by)) > 0)
	),

	-- PRIMARY KEY
	CONSTRAINT pk_com_history_event PRIMARY KEY (tenant_id, branch_id, event_id)
);

CREATE INDEX ix_com_history_event_history ON public.com_history_event USING btree (history_id, sort_order);
CREATE INDEX idx_com_history_event_scope_history ON public.com_history_event (tenant_id, branch_id, history_id, sort_order);

ALTER TABLE public.com_history_event ADD CONSTRAINT fk_com_history_event_history
	FOREIGN KEY (tenant_id, branch_id, history_id)
	REFERENCES public.com_history(tenant_id, branch_id, history_id) ON DELETE CASCADE;

COMMENT ON TABLE public.com_history_event IS '교회연혁 이벤트 테이블';

COMMENT ON COLUMN public.com_history_event.tenant_id IS '기관 식별자';
COMMENT ON COLUMN public.com_history_event.branch_id IS '기관 내 사업장 식별자';
COMMENT ON COLUMN public.com_history_event.event_id IS '행사 식별자';
COMMENT ON COLUMN public.com_history_event.history_id IS '이력 식별자';
COMMENT ON COLUMN public.com_history_event.event_date IS '표시용 날짜 (예: 03.10)';
COMMENT ON COLUMN public.com_history_event.description IS '이벤트 설명';
COMMENT ON COLUMN public.com_history_event.images IS '이미지 경로 배열(JSONB)';
COMMENT ON COLUMN public.com_history_event.use_yn IS '업무 사용 여부(Y/N)';
COMMENT ON COLUMN public.com_history_event.sort_order IS '정렬 순서';
COMMENT ON COLUMN public.com_history_event.reg_user IS '원본 등록 작업자 값';
COMMENT ON COLUMN public.com_history_event.reg_dtm IS '원본 등록 시각';
COMMENT ON COLUMN public.com_history_event.reg_ip IS '원본 등록 IP 주소';
COMMENT ON COLUMN public.com_history_event.upd_user IS '원본 수정 작업자 값';
COMMENT ON COLUMN public.com_history_event.upd_dtm IS '원본 수정 시각';
COMMENT ON COLUMN public.com_history_event.upd_ip IS '원본 수정 IP 주소';
COMMENT ON COLUMN public.com_history_event.is_deleted IS '소프트 삭제 여부';
COMMENT ON COLUMN public.com_history_event.deleted_at IS '소프트 삭제 시각';
COMMENT ON COLUMN public.com_history_event.deleted_by IS '삭제 작업자 식별값';
COMMENT ON COLUMN public.com_history_event.created_by IS '등록 작업자 식별값';
COMMENT ON COLUMN public.com_history_event.created_at IS '등록 시각';
COMMENT ON COLUMN public.com_history_event.created_ip IS '등록 요청 IP 주소';
COMMENT ON COLUMN public.com_history_event.updated_by IS '최종 수정 작업자 식별값';
COMMENT ON COLUMN public.com_history_event.updated_at IS '최종 수정 시각';
COMMENT ON COLUMN public.com_history_event.updated_ip IS '최종 수정 요청 IP 주소';

ALTER TABLE public.com_history_event OWNER TO church_owner;
GRANT ALL ON TABLE public.com_history_event TO church_owner;
