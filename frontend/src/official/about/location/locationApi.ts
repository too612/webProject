import client from '@/common/api/api.client';
import type { ApiResponse } from '@/common/api/api.types';
import type { LocationInfo } from './LocationModel';

/**
 * 오시는 길 본문과 지도 링크·좌표가 화면에서 바로 표시할 수 있는 형태인지 확인한다.
 */
function isLocationInfo(value: unknown): value is LocationInfo {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<LocationInfo>;
  return (
    typeof candidate.title === 'string'
    && typeof candidate.subtitle === 'string'
    && typeof candidate.address === 'string'
    && typeof candidate.phone === 'string'
    && typeof candidate.hours === 'string'
    && typeof candidate.notice === 'string'
    && typeof candidate.naverMapUrl === 'string'
    && typeof candidate.kakaoMapUrl === 'string'
    && (candidate.lat === undefined || typeof candidate.lat === 'number')
    && (candidate.lng === undefined || typeof candidate.lng === 'number')
  );
}

export const locationApi = {
  /**
   * 오시는 길 정보를 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   */
  async getLocationInfo(): Promise<LocationInfo | null> {
    const response = await client.get<ApiResponse<unknown>>(
      '/official/about/location',
    );
    const apiResponse = response.data;
    checkResponse(apiResponse);
    const payload = apiResponse.data;
    if (payload == null) return null;
    if (!isLocationInfo(payload)) {
      throw new Error('오시는 길 응답 형식이 올바르지 않습니다.');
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
  if (typeof response?.message === 'string' && response.message.trim()) {
    throw new Error(response.message);
  }
  throw new Error();
}
