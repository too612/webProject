import client from '../../../common/api/api.client';
import { getApiErrorMessage } from '../../../common/api/apiError';
import type { ApiResponse } from '../../../common/api/api.types';
import type { CourseContent } from './courseModel';

/**
 * 응답이 화면에서 사용하는 양육과정 구조인지 확인한다.
 */
function isCourseContent(value: unknown): value is CourseContent {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const candidate = value as Partial<CourseContent>;
  return (
    typeof candidate.headline === 'string'
    && typeof candidate.summary === 'string'
    && Array.isArray(candidate.steps)
  );
}

export const courseApi = {
  /**
   * 양육과정 화면에 표시할 내용을 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   */
  async getCourseContent(): Promise<CourseContent | null> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/training/course');
      checkResponse(response.data, '양육과정 조회에 실패했습니다.');
      const payload = response.data.data;
      if (payload == null) return null;
      // 현재 서버의 고정 자리표시자는 등록된 양육과정 콘텐츠가 아니다.
      if (isCoursePlaceholder(payload)) return null;
      if (!isCourseContent(payload)) {
        throw new Error('양육과정 응답 형식이 올바르지 않습니다.');
      }
      return payload;
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '양육과정 조회 중 오류가 발생했습니다.'));
    }
  },
};

function isCoursePlaceholder(value: unknown): boolean {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return false;
  const candidate = value as Record<string, unknown>;
  return candidate.id === 1
    && candidate.title === 'Course'
    && candidate.content === 'Course content template';
}

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 */
function checkResponse(response: ApiResponse<unknown>, fallbackMessage: string): void {
  if (response?.success === true) return;
  const message = typeof response?.message === 'string' ? response.message.trim() : '';
  throw new Error(message || fallbackMessage);
}
