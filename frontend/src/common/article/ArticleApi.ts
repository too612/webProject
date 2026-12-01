/**
 * File Name   : ArticleApi
 * Description : 공통 게시글 API 통신 모듈
 * -----------------------------------------------------------------------------
 * 목록·상세·저장·삭제 응답의 success를 확인하고, 형식이 다르면 오류로 알린다.
 * 호출 화면이 오류 문구와 재시도를 표시한다.
 */
import client from "../../common/api/api.client";
import { getApiErrorMessage } from "../api/apiError";
import type {
  ArticleItem,
  ArticleListQuery,
  PrevNextItem,
} from "./ArticleModel";

interface ApiResponse<T> {
  success: boolean;
  data: T;
  message: string;
  statusCode: number;
  timestamp?: string;
}

interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export const articleApi = {
  getList: (query: ArticleListQuery) => {
    const params = new URLSearchParams();
    Object.entries(query).forEach(([key, val]) => {
      if (val !== undefined && val !== null && val !== "")
        params.append(key, String(val));
    });
    return request(
      () =>
        client.get<ApiResponse<unknown>>(`/common/article?${params.toString()}`),
      "게시글 목록 조회에 실패했습니다.",
      (payload) => {
        const message = "게시글 목록 응답 형식이 올바르지 않습니다.";
        const page = expectObject(payload, message);
        if (
          !Array.isArray(page.content) ||
          !page.content.every(isArticleItem) ||
          !isNonNegativeInteger(page.totalElements) ||
          !isNonNegativeInteger(page.totalPages) ||
          !isNonNegativeInteger(page.number) ||
          !isPositiveInteger(page.size)
        ) {
          throw new Error(message);
        }
        return page as unknown as PageResponse<ArticleItem>;
      },
    );
  },

  getView: (articleId: number, password?: string) => {
    return request(
      () =>
        client.get<ApiResponse<unknown>>(`/common/article/${articleId}`, {
          params: { password },
        }),
      "게시글 조회에 실패했습니다.",
      (payload) => expectArticleItem(payload, "게시글 응답 형식이 올바르지 않습니다."),
    );
  },

  getPrevNext: (
    articleId: number,
    menuKey: string,
    templateCode: string,
    sortField?: string,
    sortOrder?: string,
  ) => {
    const params = new URLSearchParams({
      menuKey,
      templateCode,
      sortField: sortField || "created_at",
      sortOrder: sortOrder || "DESC",
    });
    return request(
      () =>
        client.get<ApiResponse<unknown>>(
          `/common/article/${articleId}/prev-next?${params.toString()}`,
        ),
      "이전·다음글 조회에 실패했습니다.",
      (payload) => expectPrevNextItem(payload),
    );
  },

  save: (formData: FormData) => {
    return request(
      () =>
        client.post<ApiResponse<unknown>>("/common/article", formData, {
          headers: { "Content-Type": "multipart/form-data" },
        }),
      "게시글 저장에 실패했습니다.",
      (payload) => expectArticleItem(payload, "게시글 저장 응답 형식이 올바르지 않습니다."),
    );
  },

  update: (articleId: number, formData: FormData) => {
    return request(
      () =>
        client.put<ApiResponse<unknown>>(
          `/common/article/${articleId}`,
          formData,
          {
            headers: { "Content-Type": "multipart/form-data" },
          },
        ),
      "게시글 수정에 실패했습니다.",
      (payload) => expectArticleItem(payload, "게시글 수정 응답 형식이 올바르지 않습니다."),
    );
  },

  delete: (articleId: number) => {
    return request(
      () => client.delete<ApiResponse<unknown>>(`/common/article/${articleId}`),
      "게시글 삭제에 실패했습니다.",
      () => undefined,
    );
  },

  verifyPassword: (articleId: number, password: string) => {
    return request(
      () =>
        client.post<ApiResponse<unknown>>(
          `/common/article/${articleId}/verify-password`,
          null,
          {
            params: { password },
          },
        ),
      "비밀번호 확인에 실패했습니다.",
      (payload) => {
        if (typeof payload !== "boolean") {
          throw new Error("비밀번호 확인 응답 형식이 올바르지 않습니다.");
        }
        return payload;
      },
    );
  },

  // ★ 배너 전용 (백엔드는 목록을 배열로 반환한다)
  getBanners: (type: "POPUP" | "SLIDE", limit?: number) => {
    const params = new URLSearchParams({
      menuKey: "BANNER",
      templateCode: type,
      sortField: "order_no",
      sortOrder: "ASC",
    });
    if (limit) params.set("size", String(limit));
    return request(
      () =>
        client.get<ApiResponse<unknown>>(
          `/common/article/banners?${params.toString()}`,
        ),
      "배너 조회에 실패했습니다.",
      (payload) => {
        if (!Array.isArray(payload) || !payload.every(isArticleItem)) {
          throw new Error("배너 응답 형식이 올바르지 않습니다.");
        }
        return payload as ArticleItem[];
      },
    );
  },

  reorderSlides: (slideIds: number[]) => {
    return request(
      () =>
        client.patch<ApiResponse<unknown>>(
          "/common/article/slides/reorder",
          slideIds,
        ),
      "슬라이드 순서 변경에 실패했습니다.",
      () => undefined,
    );
  },
};

/****************************************************************************************************
 * helper method
 ****************************************************************************************************/

/**
 * 요청을 보내고 공통 응답 계약(success/data)을 확인한 뒤 payload를 검증한다.
 */
async function request<T>(
  send: () => Promise<{ data: ApiResponse<unknown> }>,
  fallbackMessage: string,
  parse: (payload: unknown) => T,
): Promise<T> {
  try {
    const response = await send();
    checkResponse(response.data, fallbackMessage);
    return parse(response.data.data);
  } catch (error) {
    throw new Error(getApiErrorMessage(error, fallbackMessage));
  }
}

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 */
function checkResponse(
  response: ApiResponse<unknown> | undefined,
  fallbackMessage: string,
): void {
  if (response?.success === true) return;
  const message =
    typeof response?.message === "string" ? response.message.trim() : "";
  throw new Error(message || fallbackMessage);
}

/**
 * 게시글 payload가 객체인지 확인한다. 배열·null은 형식 오류로 처리한다.
 */
function expectObject(
  payload: unknown,
  message: string,
): Record<string, unknown> {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    throw new Error(message);
  }
  return payload as Record<string, unknown>;
}

function isArticleItem(payload: unknown): boolean {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    return false;
  }
  const article = payload as Record<string, unknown>;
  return (
    typeof article.articleId === "number" &&
    Number.isFinite(article.articleId) &&
    typeof article.title === "string" &&
    typeof article.menuKey === "string" &&
    typeof article.templateCode === "string"
  );
}

function expectArticleItem(payload: unknown, message: string): ArticleItem {
  if (!isArticleItem(payload)) {
    throw new Error(message);
  }
  return payload as ArticleItem;
}

function expectPrevNextItem(payload: unknown): PrevNextItem {
  const message = "이전·다음글 응답 형식이 올바르지 않습니다.";
  const item = expectObject(payload, message);
  const isOptionalId = (value: unknown) =>
    value === null || (typeof value === "number" && Number.isFinite(value));
  const isOptionalTitle = (value: unknown) =>
    value === null || typeof value === "string";
  if (
    !isOptionalId(item.prevId) ||
    !isOptionalId(item.nextId) ||
    !isOptionalTitle(item.prevTitle) ||
    !isOptionalTitle(item.nextTitle)
  ) {
    throw new Error(message);
  }
  return item as unknown as PrevNextItem;
}

function isNonNegativeInteger(value: unknown): value is number {
  return typeof value === "number" && Number.isInteger(value) && value >= 0;
}

function isPositiveInteger(value: unknown): value is number {
  return typeof value === "number" && Number.isInteger(value) && value > 0;
}
