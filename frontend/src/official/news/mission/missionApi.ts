import client from "../../../common/api/api.client";
import type { ApiResponse } from "../../../common/api/api.types";
import {
  toMissionarySummary,
  type MissionApiResponse,
  type MissionContent,
  type MissionarySummary,
} from "./missionModel";

/**
 * 선교지소식 API 통신 모듈
 */
export const missionApi = {
  /**
   * 현재 요청 범위의 선교사 요약 목록을 조회한다.
   * @returns 화면 표시용 선교사 요약 목록
   */
  async getInfo(): Promise<MissionarySummary[]> {
    const response = await client.get<ApiResponse<unknown>>(
      "/official/news/mission/getInfo",
    );
    checkResponse(response.data);
    const data = response.data.data;
    if (!Array.isArray(data)) {
      throw new Error("선교지소식 응답 형식이 올바르지 않습니다.");
    }
    return data.map((item) => toMissionarySummary(item as MissionApiResponse));
  },

  /**
   * 선교지소식 화면에 표시할 내용을 조회한다.
   */
  async getMissionContent(): Promise<MissionContent> {
    const missionaries = await missionApi.getInfo();
    return {
      headline: "선교지소식",
      summary:
        "다사랑교회가 후원하고 파송한 선교사님들의 소중한 이야기입니다. 기도와 후원으로 함께 동역해 주세요.",
      missionaries,
      letters: [],
    };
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
  throw new Error("선교지소식 데이터 조회에 실패했습니다.");
}
