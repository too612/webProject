/**
 * File Name   : liveApi
 * Description : 온라인 예배 영상·실시간 방송 상태 API 통신 모듈
 */

import client from '../../../common/api/api.client';
import type { ApiResponse } from '../../../common/api/api.types';
import { getApiErrorMessage } from '../../../common/api/apiError';
import { parseLiveItems, parseLiveStreamStatus } from './liveModel';
import type { LiveItem, LiveStreamStatus } from './liveModel';

/****************************************************************************************************
 * api method (조회)
 ****************************************************************************************************/

export const liveApi = {
  /**
   * 예배 구분별 온라인 예배 영상 목록을 조회한다.
   */
  async getLiveItems(category: string): Promise<LiveItem[]> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/worship/live', { params: { category } });
      checkResponse(response.data, '온라인 예배 조회에 실패했습니다.');
      return parseLiveItems(response.data.data);
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '온라인 예배 조회 중 오류가 발생했습니다.'));
    }
  },

  /**
   * 현재 실시간 라이브 방송 상태를 조회한다.
   * 조회 실패는 호출 화면이 기존 라이브 embed로 폴백할 수 있도록 오류로 전달한다.
   */
  async getLiveStreamStatus(): Promise<LiveStreamStatus> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/worship/live/stream');
      checkResponse(response.data, '라이브 방송 상태 조회에 실패했습니다.');
      return parseLiveStreamStatus(response.data.data);
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '라이브 방송 상태를 확인하지 못했습니다.'));
    }
  },
};

/****************************************************************************************************
 * helper method
 ****************************************************************************************************/

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 */
function checkResponse(response: ApiResponse<unknown>, fallbackMessage: string): void {
  if (response?.success === true) return;
  const message = typeof response?.message === 'string' ? response.message.trim() : '';
  throw new Error(message || fallbackMessage);
}
