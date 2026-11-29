import client from '@/common/api/api.client';
import type { ApiResponse } from '@/common/api/api.types';
import type { LocationInfo } from './LocationModel';

export const locationApi = {
  async getLocationInfo(): Promise<LocationInfo | null> {
    const response = await client.get<ApiResponse<LocationInfo>>(
      '/official/about/location',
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
  if (typeof response?.message === 'string' && response.message.trim()) {
    throw new Error(response.message);
  }
  throw new Error();
}