import client from "@/common/api/api.client";
import type { ApiResponse } from "@/common/api/api.types";
import type {
  ContributionAccount,
  ContributionInfo,
  ContributionRule,
} from "./contributionModel";

/**
 * 헌금 계좌 한 건이 화면에 표시할 필수 항목을 모두 갖췄는지 확인한다.
 */
function isContributionAccount(value: unknown): value is ContributionAccount {
  if (!value || typeof value !== "object") return false;
  const candidate = value as Partial<ContributionAccount>;
  return (
    typeof candidate.accountType === "string"
    && typeof candidate.accountLabel === "string"
    && typeof candidate.bankName === "string"
    && typeof candidate.accountNumber === "string"
    && typeof candidate.accountHolder === "string"
  );
}

/**
 * 헌금 약자 안내 한 건이 목적과 약자를 모두 갖췄는지 확인한다.
 */
function isContributionRule(value: unknown): value is ContributionRule {
  if (!value || typeof value !== "object") return false;
  const candidate = value as Partial<ContributionRule>;
  return (
    typeof candidate.purpose === "string"
    && typeof candidate.abbreviation === "string"
  );
}

/**
 * 헌금 안내 본문과 계좌·약자 목록이 화면에서 바로 표시할 수 있는 형태인지 확인한다.
 */
function isContributionInfo(value: unknown): value is ContributionInfo {
  if (!value || typeof value !== "object") return false;
  const candidate = value as Partial<ContributionInfo>;
  return (
    typeof candidate.title === "string"
    && typeof candidate.subtitle === "string"
    && typeof candidate.namingGuide === "string"
    && typeof candidate.namingExample === "string"
    && Array.isArray(candidate.accounts)
    && candidate.accounts.every((account) => isContributionAccount(account))
    && Array.isArray(candidate.rules)
    && candidate.rules.every((rule) => isContributionRule(rule))
  );
}

export const contributionApi = {
  /**
   * 헌금 안내를 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   * @returns 헌금 안내. 조회 결과가 없으면 null
   */
  async getInfo(): Promise<ContributionInfo | null> {
    const response = await client.get<ApiResponse<unknown>>(
      "/official/about/contribution",
    );
    const apiResponse = response.data;
    checkResponse(apiResponse);
    const payload = apiResponse.data;
    if (payload == null) return null;
    if (!isContributionInfo(payload)) {
      throw new Error("헌금 안내 응답 형식이 올바르지 않습니다.");
    }
    return payload;
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 오류를 던진다.
 * 서버 메시지가 없으면 빈 메시지로 던져 Hook이 작업별 기본 문구를 붙이도록 한다.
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
