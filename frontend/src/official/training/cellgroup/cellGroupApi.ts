import client from '../../../common/api/api.client';
import { getApiErrorMessage } from '../../../common/api/apiError';
import type { ApiResponse } from '../../../common/api/api.types';
import type { CellGroupCategory, CellGroupContent } from './cellGroupModel';

function isCellGroupCategory(value: unknown): value is CellGroupCategory {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<CellGroupCategory>;
  return typeof candidate.code === 'string' && candidate.code.trim().length > 0
    && typeof candidate.name === 'string' && candidate.name.trim().length > 0;
}

/**
 * 셀모임 구성원 한 명의 필수 값을 확인한다.
 */
function isCellMember(value: unknown): value is CellGroupContent['groups'][number]['members'][number] {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<CellGroupContent['groups'][number]['members'][number]>;
  return typeof candidate.name === 'string' && typeof candidate.role === 'string';
}

/**
 * 셀모임 한 팀의 제목·소개와 구성원 목록을 확인한다.
 */
function isCellGroup(value: unknown): value is CellGroupContent['groups'][number] {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<CellGroupContent['groups'][number]>;
  const optionalStringFields = ['deptCode', 'subtitle', 'pastorName', 'elderName', 'meetingInfo', 'imageUrl'] as const;
  return typeof candidate.title === 'string'
    && typeof candidate.description === 'string'
    && typeof candidate.categoryCode === 'string'
    && typeof candidate.categoryName === 'string'
    && optionalStringFields.every((field) => candidate[field] == null || typeof candidate[field] === 'string')
    && (candidate.imageUrls == null || (Array.isArray(candidate.imageUrls)
      && candidate.imageUrls.every((url) => typeof url === 'string' && url.trim().length > 0)))
    && Array.isArray(candidate.members)
    && candidate.members.every((member) => isCellMember(member));
}

/**
 * 응답이 화면에서 사용하는 셀가족공동체 구조인지 확인한다.
 */
function isCellGroupContent(value: unknown): value is CellGroupContent {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<CellGroupContent>;
  if (typeof candidate.headline !== 'string' || typeof candidate.summary !== 'string'
    || !Array.isArray(candidate.categories) || !candidate.categories.every(isCellGroupCategory)
    || !Array.isArray(candidate.groups)) return false;
  const categories = new Map(candidate.categories.map((category) => [category.code, category.name]));
  return candidate.groups.every((group) => isCellGroup(group)
    && categories.get(group.categoryCode) === group.categoryName);
}

export const cellGroupApi = {
  /**
   * 셀가족공동체 화면에 표시할 내용을 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   */
  async getCellGroupContent(): Promise<CellGroupContent | null> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/training/cellgroup');
      checkResponse(response.data, '셀가족공동체 조회에 실패했습니다.');
      const payload = response.data.data;
      if (payload == null) return null;
      if (!isCellGroupContent(payload)) {
        throw new Error('셀가족공동체 응답 형식이 올바르지 않습니다.');
      }
      return payload;
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '셀가족공동체 조회 중 오류가 발생했습니다.'));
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
