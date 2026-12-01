import client from '@/common/api/api.client';
import { getApiErrorMessage } from '@/common/api/apiError';
import type { ApiResponse } from '@/common/api/api.types';
import type { PeopleContent } from './peopleModel';

/**
 * 응답이 화면에서 사용하는 인물 소개 구조인지 확인한다.
 */
function isPeopleContent(value: unknown): value is PeopleContent {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const candidate = value as Partial<PeopleContent>;
  const pastor = candidate.pastor;
  return (
    typeof candidate.headline === 'string'
    && typeof candidate.summary === 'string'
    && !!pastor
    && typeof pastor.name === 'string'
    && typeof pastor.title === 'string'
    && typeof pastor.greeting === 'string'
    && Array.isArray(pastor.educations)
    && Array.isArray(pastor.careers)
    && Array.isArray(candidate.leaders)
    && candidate.leaders.every((leader) =>
      !!leader && typeof leader.name === 'string'
      && typeof leader.role === 'string'
      && typeof leader.ministry === 'string'
      && Array.isArray(leader.educations)
      && Array.isArray(leader.careers))
  );
}

export const peopleApi = {
  /**
   * 섬기는 사람들 화면에 표시할 내용을 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   */
  async getPeopleContent(): Promise<PeopleContent | null> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/about/people');
      checkResponse(response.data, '섬기는 사람들 조회에 실패했습니다.');
      const payload = response.data.data;
      if (payload == null) return null;
      if (!isPeopleContent(payload)) {
        throw new Error('섬기는 사람들 응답 형식이 올바르지 않습니다.');
      }
      return payload;
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '섬기는 사람들 조회 중 오류가 발생했습니다.'));
    }
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 */
function checkResponse(response: ApiResponse<unknown>, fallbackMessage: string): void {
  if (response?.success === true) return;
  const message = typeof response?.message === 'string' ? response.message.trim() : '';
  throw new Error(message || fallbackMessage);
}
