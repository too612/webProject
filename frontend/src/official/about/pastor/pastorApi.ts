/**
 * File Name   : pastorApi
 * Description : 목회자소개 API 통신 모듈
 */

import client from '@/common/api/api.client';
import type { ApiResponse } from '@/common/api/api.types';
import type { PastorInfo, PastorRequest } from './pastorModel';

/****************************************************************************************************
 * api method (조회, 등록, 수정, 삭제)
 ****************************************************************************************************/

export const pastorApi = {
  /**
   * 현재 요청 범위의 목회자 프로필과 첨부 목록을 조회한다.
   * @returns 등록된 프로필. 미등록 상태이면 null
   */
  async getInfo(): Promise<PastorInfo | null> {
    const response = await client.get<ApiResponse<PastorInfo | null>>('/official/about/pastor/getInfo');
    const apiResponse = response.data;
    checkResponse(apiResponse);
    const info = apiResponse.data;
    // 미등록(null)은 정상이지만 배열·원시값처럼 프로필이 아닌 응답은 형식 오류로 알린다.
    if (info != null && (typeof info !== 'object' || Array.isArray(info))) {
      throw new Error('목회자 정보 응답 형식이 올바르지 않습니다.');
    }
    return info ?? null;
  },

  /**
   * 프로필 JSON과 신규 파일을 각각 request/files 멀티파트로 전송해 등록한다.
   * @param request 등록할 프로필
   * @param files 공통 첨부 UI에서 선택한 신규 파일
   */
  async setCreate(request: PastorRequest, files: File[]): Promise<void> {
    const formData = createProfileFormData(request, files);
    const response = await client.post<ApiResponse<void>>('/official/about/pastor/setCreate', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    checkResponse(response.data);
  },

  /**
   * 프로필 수정값, 삭제할 파일 ID와 신규 파일을 멀티파트로 전송한다.
   * @param request 수정할 프로필과 deletedFileIds
   * @param files 공통 첨부 UI에서 선택한 신규 파일
   */
  async setUpdate(request: PastorRequest, files: File[]): Promise<void> {
    const formData = createProfileFormData(request, files);
    const response = await client.put<ApiResponse<void>>('/official/about/pastor/setUpdate', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    checkResponse(response.data);
  },

  /**
   * 현재 요청 범위의 프로필과 연결된 첨부파일의 소프트 삭제를 요청한다.
   * 작업자와 기관·사업장 범위는 서버에서 확인하므로 별도 파라미터를 전송하지 않는다.
   */
  async delRemove(): Promise<void> {
    const response = await client.delete<ApiResponse<void>>('/official/about/pastor/delRemove');
    checkResponse(response.data);
  },
};

/**
 * 등록·수정에 필요한 JSON 요청과 신규 파일을 멀티파트로 묶는다.
 */
function createProfileFormData(request: PastorRequest, files: File[]): FormData {
  const formData = new FormData();
  formData.append('request', new Blob([JSON.stringify(request)], { type: 'application/json' }));
  files.forEach((file) => formData.append('files', file));
  return formData;
}

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 Hook에서 처리하도록 오류를 전달한다.
 * 서버 메시지가 없으면 Hook이 작업별 기본 문구를 붙이도록 빈 메시지로 던진다.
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
