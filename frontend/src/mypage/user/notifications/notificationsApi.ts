import client from "../../../common/api/api.client";
import { getApiErrorMessage } from "../../../common/api/apiError";
import type { ApiResponse } from "../../../common/api/api.types";
import type { MypageNotificationSettings } from "./notificationsModel";

export const mypageNotificationsApi = {
  async getNotificationSettings(): Promise<MypageNotificationSettings> {
    try {
      const { data } = await client.get<ApiResponse<MypageNotificationSettings>>("/mypage/user/notifications");
      if (!data.success || typeof data.data?.newsletter !== "boolean") {
        throw new Error(data.message || "알림 설정 응답이 올바르지 않습니다.");
      }
      return { newsletter: data.data.newsletter };
    } catch (error) {
      throw new Error(getApiErrorMessage(error, "알림 설정을 불러오지 못했습니다."));
    }
  },

  async updateNotificationSettings(settings: MypageNotificationSettings, marketingVersion?: string): Promise<void> {
    try {
      const { data } = await client.put<ApiResponse<unknown>>("/mypage/user/notifications", {
        newsletter: settings.newsletter, marketingVersion,
      });
      if (!data.success) throw new Error(data.message || "알림 설정을 저장하지 못했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, "알림 설정을 저장하지 못했습니다."));
    }
  },
};
