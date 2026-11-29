import client from '@/common/api/api.client';
import type { ApiResponse } from '@/common/api/api.types';
import type { PeopleContent } from './peopleModel';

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
  async getPeopleContent(): Promise<PeopleContent | null> {
    const response = await client.get<ApiResponse<PeopleContent>>('/official/about/people');
    if (response.data?.success !== true) {
      throw new Error(response.data?.message?.trim() || '섬기는 사람들 조회에 실패했습니다.');
    }
    const payload = response.data.data;
    if (payload == null) return null;
    if (!isPeopleContent(payload)) throw new Error('섬기는 사람들 응답 형식이 올바르지 않습니다.');
    return payload;
  },
};