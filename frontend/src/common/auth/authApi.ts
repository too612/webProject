import client from "../../common/api/api.client";
import type { ApiResponse } from "../../common/api/api.types";
import type { PermissionEntry, ServiceAccess, UserType } from "./authModel";
import { getApiErrorMessage } from "../api/apiError";

type GetCurrentUserApiResponse = UserType;
type CheckSessionApiResponse = {
  authenticated: boolean;
  erpAllowed?: boolean;
  communityAllowed?: boolean;
  mypageAllowed?: boolean;
  systemAllowed?: boolean;
};

export function getServiceAccess(session: CheckSessionApiResponse): ServiceAccess {
  const { erpAllowed, communityAllowed, mypageAllowed, systemAllowed } = session;
  if ([erpAllowed, communityAllowed, mypageAllowed, systemAllowed].some((value) => typeof value !== "boolean")) {
    throw new Error("서비스 접근 권한을 확인하지 못했습니다.");
  }
  return {
    erp: erpAllowed === true, community: communityAllowed === true,
    mypage: mypageAllowed === true, system: systemAllowed === true,
  };
}

export const authApi = {
  getProgramPermission: async (programId: string): Promise<PermissionEntry> => {
    const response = await client.get<ApiResponse<PermissionEntry>>(
      `/auth/permissions/programs/${encodeURIComponent(programId)}`,
    );
    const entry = response.data.data;
    if (!response.data.success || entry?.programId !== programId || !Array.isArray(entry.actions)
      || !entry.actions.every((action) => typeof action === "string" && /^[A-Z][A-Z0-9_]*$/.test(action))) {
      throw new Error("프로그램 권한 응답이 올바르지 않습니다.");
    }
    return entry;
  },

  logout: async (): Promise<boolean> => {
    try {
      await client.post("/auth/logout");
      localStorage.removeItem("authToken");
      localStorage.removeItem("currentUser");
      return true;
    } catch {
      localStorage.removeItem("authToken");
      localStorage.removeItem("currentUser");
      return false;
    }
  },

  getCurrentUser: async (): Promise<GetCurrentUserApiResponse | null> => {
    try {
      const response =
        await client.get<ApiResponse<GetCurrentUserApiResponse>>("/auth/me");
      return response.data.data || null;
    } catch {
      return null;
    }
  },

  checkSession: async (): Promise<CheckSessionApiResponse> => {
    try {
      const response =
        await client.get<ApiResponse<CheckSessionApiResponse>>("/auth/check");
      if (response.data.statusCode === 401) return { authenticated: false };
      if (!response.data.success || typeof response.data.data?.authenticated !== "boolean") {
        throw new Error("로그인 상태 확인 응답이 올바르지 않습니다.");
      }
      return response.data.data;
    } catch (error) {
      if (typeof error === "object" && error !== null && "response" in error) {
        const response = error.response;
        if (typeof response === "object" && response !== null
          && "status" in response && response.status === 401) return { authenticated: false };
      }
      throw new Error(getApiErrorMessage(error, "로그인 상태를 확인하지 못했습니다. 다시 시도해 주세요."));
    }
  },
};
