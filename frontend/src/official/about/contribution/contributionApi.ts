import client from "@/common/api/api.client";
import type { ApiResponse } from "@/common/api/api.types";
import type { ContributionInfo } from "./contributionModel";

export const contributionApi = {
  /**
   * 헌금 안내를 조회한다.
   * @returns 헌금 안내. 조회 결과가 없으면 null
   */
  async getInfo(): Promise<ContributionInfo | null> {
    const response = await client.get<ApiResponse<ContributionInfo>>(
      "/official/about/contribution",
    );
    const apiResponse = response.data;
    checkResponse(apiResponse);
    return apiResponse.data ?? null;
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 오류를 던진다.
 */
function checkResponse(response: ApiResponse<unknown>): void {
  if (response?.success === true) {
    return;
  }
  if (typeof response?.message === "string" && response.message.trim()) {
    throw new Error(response.message);
  }
  throw new Error();
}
