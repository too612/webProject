import { isAxiosError } from "axios";
import client from "../../api/api.client";
import { getApiErrorMessage } from "../../api/apiError";
import type { ApiResponse } from "../../api/api.types";
import type { TestCorp, TestLoginResponse, TestPage, TestUser } from "./testLoginModel";

async function getData<T>(request: Promise<{ data: ApiResponse<T> }>, notFoundMessage?: string): Promise<T> {
  try {
    const response = await request;
    if (!response.data.success || response.data.data == null) {
      throw new Error(response.data.message || "요청 처리에 실패했습니다.");
    }
    return response.data.data;
  } catch (error) {
    if (notFoundMessage && isAxiosError(error) && error.response?.status === 404) {
      throw new Error(notFoundMessage);
    }
    throw new Error(getApiErrorMessage(error, "요청 처리에 실패했습니다."));
  }
}

export const testLoginApi = {
  corps(name: string, domain: string, page: number) {
    return getData(
      client.get<ApiResponse<TestPage<TestCorp>>>("/auth/test-login/corps", {
        params: { name, domain, page },
      }),
      "테스트 로그인 API를 사용할 수 없습니다. 백엔드를 재시작하고 dev 프로파일과 APP_TEST_LOGIN_ENABLED=true, SERVER_ADDRESS=127.0.0.1 설정을 확인해 주세요.",
    );
  },
  async selectScope(corp: TestCorp) {
    try {
      const { data } = await client.post<ApiResponse<void>>("/auth/test-login/scope", {
        tenantId: corp.tenantId, branchId: corp.branchId,
      });
      if (!data.success) throw new Error(data.message || "사업장 선택에 실패했습니다.");
    } catch (error) {
      throw new Error(getApiErrorMessage(error, "사업장 선택에 실패했습니다."));
    }
  },
  users(name: string, department: string, page: number) {
    return getData(client.get<ApiResponse<TestPage<TestUser>>>("/auth/test-login/users", {
      params: { name, department, page },
    }));
  },
  login(userId: string) {
    return getData(client.post<ApiResponse<TestLoginResponse>>("/auth/test-login/login", { userId }));
  },
};
