import client from '../../../common/api/api.client';
import { getApiErrorMessage } from '../../../common/api/apiError';
import type { ApiResponse } from '../../../common/api/api.types';
import type { HistoryContent, HistoryRequest } from './historyModel';

function isHistoryIdentifier(value: unknown): boolean {
  if (value === undefined || value === null) return true;
  if (typeof value === 'number') return Number.isSafeInteger(value);
  return typeof value === 'string' && value.length <= 20 && /^-?(0|[1-9]\d*)$/.test(value)
    && BigInt(value) >= -9223372036854775808n && BigInt(value) <= 9223372036854775807n;
}

function isImageIdentifier(value: unknown): boolean {
  return (typeof value === 'string' && /^\d+$/.test(value))
    || (typeof value === 'number' && Number.isSafeInteger(value) && value >= 0);
}

function requireSuccess(response: ApiResponse<unknown>, fallback: string): void {
  if (response.success !== true) throw new Error(response.message?.trim() || fallback);
}

function isHistoryTimelineItem(value: unknown): value is HistoryContent['timeline'][number] {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const candidate = value as Partial<HistoryContent['timeline'][number]>;
  const isEventItem = (event: unknown): boolean => {
    if (!event || typeof event !== 'object') {
      return false;
    }

    const eventCandidate = event as {
      eventId?: unknown; date?: unknown; description?: unknown; images?: unknown; imageIds?: unknown
    };
    const validImages =
      eventCandidate.images === undefined
      || (Array.isArray(eventCandidate.images) && eventCandidate.images.every((image) => typeof image === 'string'));
    const validImageIds = eventCandidate.imageIds === undefined
      || (Array.isArray(eventCandidate.imageIds)
        && eventCandidate.imageIds.every(isImageIdentifier));

    return isHistoryIdentifier(eventCandidate.eventId)
      && typeof eventCandidate.date === 'string'
      && typeof eventCandidate.description === 'string'
      && validImages && validImageIds;
  };

  return isHistoryIdentifier(candidate.historyId)
    && typeof candidate.year === 'string'
    && Array.isArray(candidate.events)
    && candidate.events.every((event) => isEventItem(event));
}

function isHistoryContent(value: unknown): value is HistoryContent {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const candidate = value as Partial<HistoryContent>;
  return (
    Array.isArray(candidate.timeline)
    && candidate.timeline.every((item) => isHistoryTimelineItem(item))
  );
}

export const historyApi = {
  async getHistoryContent(): Promise<HistoryContent | null> {
    try {
      const response = await client.get<ApiResponse<HistoryContent>>('/official/about/history/getInfo');
      requireSuccess(response.data, '연혁 조회에 실패했습니다.');
      const payload = response.data.data;
      if (payload == null) return null;
      if (!isHistoryContent(payload)) throw new Error('연혁 응답 형식이 올바르지 않습니다.');
      return payload;
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '요청 처리 중 오류가 발생했습니다.'));
    }
  },

  async setCreate(request: HistoryRequest): Promise<void> {
    try {
      const response = await client.post<ApiResponse<void>>('/official/about/history/setCreate', request);
      requireSuccess(response.data, '연혁 정보 등록에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '연혁 정보 등록에 실패했습니다.'));
    }
  },

  async setUpdate(request: HistoryRequest): Promise<void> {
    try {
      const response = await client.put<ApiResponse<void>>('/official/about/history/setUpdate', request);
      requireSuccess(response.data, '연혁 정보 수정에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '연혁 정보 수정에 실패했습니다.'));
    }
  },

  async delRemove(): Promise<void> {
    try {
      const response = await client.delete<ApiResponse<void>>('/official/about/history/delRemove');
      requireSuccess(response.data, '연혁 정보 삭제에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '연혁 정보 삭제에 실패했습니다.'));
    }
  },
};


