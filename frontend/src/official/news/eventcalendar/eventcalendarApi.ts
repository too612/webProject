/**
 * File Name   : eventcalendarApi
 * Description : 행사달력 API 통신 모듈
 */

import client from "../../../common/api/api.client";
import type { ApiResponse } from "../../../common/api/api.types";
import { getApiErrorMessage } from "../../../common/api/apiError";
import {
  parseChurchEventCategoryList,
  parseChurchEventList,
} from "./eventcalendarModel";
import type {
  ChurchEvent,
  ChurchEventCategory,
  ChurchEventRequest,
} from "./eventcalendarModel";

const DEFAULT_ERROR_MESSAGE = "요청 처리 중 오류가 발생했습니다.";

/****************************************************************************************************
 * api method (조회, 등록, 수정, 삭제)
 ****************************************************************************************************/

export const eventCalendarApi = {
  async getList(): Promise<ChurchEvent[]> {
    try {
      const response = await client.get<ApiResponse<unknown>>(
        "/official/news/eventcalendar/getList",
      );
      checkResponse(response.data, "행사달력 데이터 조회에 실패했습니다.");
      return parseChurchEventList(response.data.data);
    } catch (error) {
      throw new Error(getApiErrorMessage(error, DEFAULT_ERROR_MESSAGE));
    }
  },

  async getCategoryList(): Promise<ChurchEventCategory[]> {
    try {
      const response = await client.get<ApiResponse<unknown>>(
        "/official/news/eventcalendar/getCategoryList",
      );
      checkResponse(response.data, "행사 구분 데이터 조회에 실패했습니다.");
      return parseChurchEventCategoryList(response.data.data);
    } catch (error) {
      throw new Error(getApiErrorMessage(error, DEFAULT_ERROR_MESSAGE));
    }
  },

  async setCreate(request: ChurchEventRequest): Promise<void> {
    try {
      const response = await client.post<ApiResponse<void>>(
        "/official/news/eventcalendar/setCreate",
        request,
      );
      checkResponse(response.data, "행사 일정 등록에 실패했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, DEFAULT_ERROR_MESSAGE));
    }
  },

  async setUpdate(eventKey: string, request: ChurchEventRequest): Promise<void> {
    try {
      const response = await client.put<ApiResponse<void>>(
        `/official/news/eventcalendar/setUpdate/${eventKey}`,
        request,
      );
      checkResponse(response.data, "행사 일정 수정에 실패했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, DEFAULT_ERROR_MESSAGE));
    }
  },

  async delRemove(eventKey: string): Promise<void> {
    try {
      const response = await client.delete<ApiResponse<void>>(
        `/official/news/eventcalendar/delRemove/${eventKey}`,
      );
      checkResponse(response.data, "행사 일정 삭제에 실패했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, DEFAULT_ERROR_MESSAGE));
    }
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 * @param response 표준 업무 응답
 * @param fallbackMessage 서버 메시지가 없을 때 사용할 문구
 */
function checkResponse(response: ApiResponse<unknown>, fallbackMessage: string): void {
  if (response?.success === true) {
    return;
  }
  if (typeof response?.message === "string" && response.message.trim()) {
    throw new Error(response.message);
  }
  throw new Error(fallbackMessage);
}
