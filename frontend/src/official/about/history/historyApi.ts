/**
 * File Name   : historyApi
 * Description : 연혁 API 통신 및 응답 형식 검증
 */

import client from "../../../common/api/api.client";
import { getApiErrorMessage } from "../../../common/api/apiError";
import type { ApiResponse } from "../../../common/api/api.types";
import type { HistoryContent, HistoryRequest } from "./historyModel";

/****************************************************************************************************
 * validation method (연혁 조회 응답과 식별자 검증)
 ****************************************************************************************************/

/**
 * DB bigint 식별자 형식을 확인한다. null/undefined는 아직 저장되지 않은 신규 행이다.
 */
function isHistoryIdentifier(value: unknown): boolean {
  if (value === undefined || value === null) return true;
  if (typeof value === "number") return Number.isSafeInteger(value);
  return (
    typeof value === "string" &&
    value.length <= 20 &&
    /^-?(0|[1-9]\d*)$/.test(value) &&
    BigInt(value) >= -9223372036854775808n &&
    BigInt(value) <= 9223372036854775807n
  );
}

/**
 * 첨부 ID는 큰 정수 응답도 정밀도를 잃지 않는 문자열로 받을 수 있다.
 */
function isImageIdentifier(value: unknown): boolean {
  return (
    (typeof value === "string" && /^\d+$/.test(value)) ||
    (typeof value === "number" &&
      Number.isSafeInteger(value) &&
      value >= 0)
  );
}

/**
 * HTTP 성공과 별개인 표준 업무 응답의 success 여부를 확인한다.
 */
function checkResponse(response: ApiResponse<unknown>, fallback: string): void {
  if (response.success !== true) {
    throw new Error(response.message?.trim() || fallback);
  }
}

/**
 * 연혁 사건 한 건의 필수 텍스트와 선택 이미지 목록을 확인한다.
 */
function isHistoryEventItem(
  value: unknown,
): value is HistoryContent["timeline"][number]["events"][number] {
  if (!value || typeof value !== "object") return false;

  const event = value as {
    eventId?: unknown;
    date?: unknown;
    description?: unknown;
    images?: unknown;
    imageIds?: unknown;
  };
  const hasValidImages =
    event.images === undefined ||
    (Array.isArray(event.images) &&
      event.images.every((image) => typeof image === "string"));
  const hasValidImageIds =
    event.imageIds === undefined ||
    (Array.isArray(event.imageIds) &&
      event.imageIds.every(isImageIdentifier));

  return (
    isHistoryIdentifier(event.eventId) &&
    typeof event.date === "string" &&
    typeof event.description === "string" &&
    hasValidImages &&
    hasValidImageIds
  );
}

/**
 * 연도 한 건과 그 아래 모든 사건이 화면에서 처리 가능한 구조인지 확인한다.
 */
function isHistoryTimelineItem(
  value: unknown,
): value is HistoryContent["timeline"][number] {
  if (!value || typeof value !== "object") return false;

  const item = value as Partial<HistoryContent["timeline"][number]>;
  return (
    isHistoryIdentifier(item.historyId) &&
    typeof item.year === "string" &&
    Array.isArray(item.events) &&
    item.events.every(isHistoryEventItem)
  );
}

/**
 * 잘못된 응답을 빈 연혁으로 처리하지 않도록 전체 응답 트리를 검증한다.
 */
function isHistoryContent(value: unknown): value is HistoryContent {
  if (!value || typeof value !== "object") return false;

  const content = value as Partial<HistoryContent>;
  return (
    Array.isArray(content.timeline) &&
    content.timeline.every(isHistoryTimelineItem)
  );
}

/****************************************************************************************************
 * api method (조회, 등록, 수정, 삭제)
 ****************************************************************************************************/

export const historyApi = {
  /**
   * 현재 요청 범위의 연혁을 조회한다.
   * @returns 연혁이 등록되지 않은 경우 null
   */
  async getHistoryContent(): Promise<HistoryContent | null> {
    try {
      const response = await client.get<ApiResponse<HistoryContent>>(
        "/official/about/history/getInfo",
      );
      checkResponse(response.data, "연혁 조회에 실패했습니다.");
      const content = response.data.data;
      if (content == null) return null;
      if (!isHistoryContent(content)) {
        throw new Error("연혁 응답 형식이 올바르지 않습니다.");
      }
      return content;
    } catch (requestError) {
      throw new Error(
        getApiErrorMessage(requestError, "연혁 조회에 실패했습니다."),
      );
    }
  },

  /**
   * 연도·사건 목록을 등록한다.
   * @param request 저장할 연혁 목록과 삭제 첨부 ID
   */
  async setCreate(request: HistoryRequest): Promise<void> {
    try {
      const response = await client.post<ApiResponse<void>>(
        "/official/about/history/setCreate",
        request,
      );
      checkResponse(response.data, "연혁 정보 등록에 실패했습니다.");
    } catch (requestError) {
      throw new Error(
        getApiErrorMessage(requestError, "연혁 정보 등록에 실패했습니다."),
      );
    }
  },

  /**
   * 연도·사건 목록을 수정한다. 엔드포인트와 요청 본문 계약은 기존 API를 유지한다.
   * @param request 수정할 연혁 목록과 삭제 첨부 ID
   */
  async setUpdate(request: HistoryRequest): Promise<void> {
    try {
      const response = await client.put<ApiResponse<void>>(
        "/official/about/history/setUpdate",
        request,
      );
      checkResponse(response.data, "연혁 정보 수정에 실패했습니다.");
    } catch (requestError) {
      throw new Error(
        getApiErrorMessage(requestError, "연혁 정보 수정에 실패했습니다."),
      );
    }
  },

  /**
   * 현재 요청 범위의 연혁 전체 삭제를 요청한다.
   * 기관·사업장 범위와 삭제 정책은 서버가 적용한다.
   */
  async delRemove(): Promise<void> {
    try {
      const response = await client.delete<ApiResponse<void>>(
        "/official/about/history/delRemove",
      );
      checkResponse(response.data, "연혁 정보 삭제에 실패했습니다.");
    } catch (requestError) {
      throw new Error(
        getApiErrorMessage(requestError, "연혁 정보 삭제에 실패했습니다."),
      );
    }
  },
};
