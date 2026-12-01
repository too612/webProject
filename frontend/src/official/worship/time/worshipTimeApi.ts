/**
 * File Name   : worshipTimeApi
 * Description : 예배시간 조회·저장·삭제 API 통신 모듈
 */

import client from '../../../common/api/api.client';
import type { ApiResponse } from '../../../common/api/api.types';
import { getApiErrorMessage } from '../../../common/api/apiError';
import { parseWorshipTimeItems } from './worshipTimeModel';
import type { WorshipTimeItem } from './worshipTimeModel';

/****************************************************************************************************
 * api method (조회, 등록, 수정, 삭제)
 ****************************************************************************************************/

export const worshipTimeApi = {
  /**
   * 현재 요청 범위의 예배시간 목록을 조회한다.
   */
  async getWorshipTimeItems(): Promise<WorshipTimeItem[]> {
    try {
      const response = await client.get<ApiResponse<unknown>>('/official/worship/time/getInfo');
      checkResponse(response.data, '예배시간 조회에 실패했습니다.');
      return parseWorshipTimeItems(response.data.data);
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '예배시간 조회 중 오류가 발생했습니다.'));
    }
  },

  /**
   * 예배시간 목록을 전체 등록한다.
   */
  async setCreate(items: WorshipTimeItem[]): Promise<void> {
    try {
      const response = await client.post<ApiResponse<void>>('/official/worship/time/setCreate', items);
      checkResponse(response.data, '예배시간 정보 등록에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '예배시간 정보 등록에 실패했습니다.'));
    }
  },

  /**
   * 예배시간 목록을 전체 수정한다.
   */
  async setUpdate(items: WorshipTimeItem[]): Promise<void> {
    try {
      const response = await client.put<ApiResponse<void>>('/official/worship/time/setUpdate', items);
      checkResponse(response.data, '예배시간 정보 수정에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '예배시간 정보 수정에 실패했습니다.'));
    }
  },

  /**
   * 예배시간 목록을 전체 삭제한다.
   */
  async delRemove(): Promise<void> {
    try {
      const response = await client.delete<ApiResponse<void>>('/official/worship/time/delRemove');
      checkResponse(response.data, '예배시간 정보 삭제에 실패했습니다.');
    } catch (error) {
      throw new Error(getApiErrorMessage(error, '예배시간 정보 삭제에 실패했습니다.'));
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
