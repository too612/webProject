import client from "../../api/api.client";
import { getApiErrorMessage } from "../../api/apiError";
import type { ApiResponse } from "../../api/api.types";
import type { TermsPolicyItem, TermsType } from "../register/registerModel";

export type TermsStatus = {
  policies: Partial<Record<TermsType, TermsPolicyItem>>;
  agreedVersions: Partial<Record<TermsType, string>>;
  requiresReconsent: boolean;
  marketingAgreed: boolean;
};

export const termsApi = {
  async status(): Promise<TermsStatus> {
    try {
      const { data } = await client.get<ApiResponse<TermsStatus>>("/auth/terms/status");
      if (!data.success || !data.data?.policies || typeof data.data.requiresReconsent !== "boolean") {
        throw new Error(data.message || "약관 상태 응답이 올바르지 않습니다.");
      }
      return data.data;
    } catch (error) {
      throw new Error(getApiErrorMessage(error, "약관 상태를 확인하지 못했습니다."));
    }
  },
  async consent(items: { termsType: TermsType; termsVersion: string; isAgreed: boolean }[]): Promise<void> {
    try {
      const { data } = await client.post<ApiResponse<unknown>>("/auth/terms/consent", { items });
      if (!data.success) throw new Error(data.message || "약관 동의를 저장하지 못했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, "약관 동의를 저장하지 못했습니다."));
    }
  },
};
