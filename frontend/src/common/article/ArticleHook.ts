import { useState, useCallback, useRef } from "react";
import { articleApi } from "./ArticleApi";
import type {
  ArticleItem,
  ArticleListQuery,
  ArticleWriteForm,
  PrevNextItem,
} from "./ArticleModel";

const INITIAL_FORM: ArticleWriteForm = {
  title: "",
  author: "",
  content: "",
  password: "",
  confirmPassword: "",
  secret: false,
  menuKey: "COMMON",
  templateCode: "DEFAULT",
  metadata: {},
};

const EMPTY_PREV_NEXT: PrevNextItem = {
  prevId: null,
  nextId: null,
  prevTitle: null,
  nextTitle: null,
};

export function useArticle() {
  // ===== 목록 상태 =====
  const [items, setItems] = useState<ArticleItem[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [listLoading, setListLoading] = useState(false);
  const [listError, setListError] = useState<string | null>(null);

  // 검색어와 검색 대상은 목록 조회 쿼리에 함께 전달한다.
  const [searchType, setSearchType] = useState<string>("title");
  const [keyword, setKeyword] = useState<string>("");

  // ===== 상세 상태 =====
  const [article, setArticle] = useState<ArticleItem | null>(null);
  const [viewLoading, setViewLoading] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);
  const [prevNext, setPrevNext] = useState<PrevNextItem>(EMPTY_PREV_NEXT);
  const latestListRequest = useRef(0);
  const latestViewRequest = useRef(0);

  // ===== 작성 상태 =====
  const [form, setForm] = useState<ArticleWriteForm>(INITIAL_FORM);
  const [writeLoading, setWriteLoading] = useState(false);
  const [writeError, setWriteError] = useState<string | null>(null);

  // ============================================================
  // 목록 조회
  // ============================================================
  const loadList = useCallback(async (query: ArticleListQuery) => {
    const requestId = ++latestListRequest.current;
    setListLoading(true);
    setListError(null);
    try {
      const pageData = await articleApi.getList(query);
      if (requestId !== latestListRequest.current) return;
      setItems(pageData.content || []);
      setTotalElements(pageData.totalElements || 0);
      setTotalPages(pageData.totalPages || 0);
      setPage(query.page || 0);
    } catch (e: any) {
      if (requestId !== latestListRequest.current) return;
      console.error("목록 조회 실패:", e);
      setListError(e.message || "목록 조회에 실패했습니다.");
      setItems([]);
      setTotalElements(0);
      setTotalPages(0);
    } finally {
      if (requestId === latestListRequest.current) setListLoading(false);
    }
  }, []);

  // ============================================================
  // 상세 조회
  // ============================================================
  const loadView = useCallback(
    async (
      articleId: number,
      password?: string,
      menuKey?: string,
      templateCode?: string,
    ) => {
      const requestId = ++latestViewRequest.current;
      setViewLoading(true);
      setViewError(null);
      setPrevNext(EMPTY_PREV_NEXT);
      try {
        const data = await articleApi.getView(articleId, password);
        if (requestId !== latestViewRequest.current) return;
        setArticle(data);

        if (menuKey && templateCode) {
          try {
            const prevNextData = await articleApi.getPrevNext(
              articleId,
              menuKey,
              templateCode,
              "created_at",
              "DESC",
            );
            if (requestId === latestViewRequest.current) setPrevNext(prevNextData);
          } catch (e) {
            if (requestId === latestViewRequest.current) {
              console.warn("이전/다음글 조회 실패:", e);
              setPrevNext(EMPTY_PREV_NEXT);
            }
          }
        }
      } catch (e: any) {
        if (requestId !== latestViewRequest.current) return;
        console.error("상세 조회 실패:", e);
        setViewError(e.message || "게시글을 불러오지 못했습니다.");
        setArticle(null);
      } finally {
        if (requestId === latestViewRequest.current) setViewLoading(false);
      }
    },
    [],
  );

  // ============================================================
  // 비밀번호 확인
  // ============================================================
  const verifyPassword = useCallback(
    async (articleId: number, password: string) => {
      return articleApi.verifyPassword(articleId, password);
    },
    [],
  );

  // ============================================================
  // 저장
  // ============================================================
  const saveArticle = useCallback(
    async (formData: FormData, isEdit: boolean, postId?: number) => {
      setWriteLoading(true);
      setWriteError(null);
      try {
        const result =
          isEdit && postId
            ? await articleApi.update(postId, formData)
            : await articleApi.save(formData);
        return result;
      } catch (e: any) {
        console.error("저장 실패:", e);
        setWriteError(e.message || "저장에 실패했습니다.");
        throw e;
      } finally {
        setWriteLoading(false);
      }
    },
    [],
  );

  // ============================================================
  // 삭제
  // ============================================================
  const deleteArticle = useCallback(async (articleId: number) => {
    await articleApi.delete(articleId);
  }, []);

  // ============================================================
  // 폼 리셋
  // ============================================================
  const resetForm = useCallback(() => {
    setForm(INITIAL_FORM);
    setWriteError(null);
  }, []);

  // ============================================================
  // 목록·상세·작성 상태를 화면에서 구조 분해해 사용한다.
  // ============================================================
  return {
    items,
    totalElements,
    totalPages,
    page,
    setPage,
    listLoading,
    listError,
    loadList,
    article,
    viewLoading,
    viewError,
    loadView,
    prevNext,
    verifyPassword,
    form,
    setForm,
    writeLoading,
    writeError,
    saveArticle,
    deleteArticle,
    resetForm,
    // 목록 화면이 검색 조건을 직접 다룰 수 있도록 함께 반환한다.
    searchType,
    keyword,
    setSearchType,
    setKeyword,
  };
}
