import client from "../../common/api/api.client";
import type { ApiResponse } from "../../common/api/api.types";
import { parseOfficialIndexData, type OfficialIndexData } from "./officialIndexModel";

/**
 * 공식 홈 화면 API 통신 모듈
 */
export const officialIndexApi = {
  /**
   * 공식 홈에 표시할 배너와 최근 게시물을 조회한다.
   * @returns 응답 형식을 검증한 화면 모델
   */
  async getInfo(): Promise<OfficialIndexData> {
    const response = await client.get<ApiResponse<unknown>>("/official/index");
    checkResponse(response.data);
    return parseOfficialIndexData(response.data.data);
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 Hook에서 처리하도록 오류를 전달한다.
 */
function checkResponse(response: ApiResponse<unknown>): void {
  if (response?.success === true) {
    return;
  }
  if (typeof response?.message === "string" && response.message.trim()) {
    throw new Error(response.message);
  }
  throw new Error("공식 홈 정보를 불러오지 못했습니다.");
}
