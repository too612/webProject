/**
 * File Name   : pastorHook
 * Description : 목회자소개 화면 상태 및 유스케이스 훅
 */

import { useCallback, useRef, useState } from 'react';
import { isAxiosError } from 'axios';
import { getApiErrorMessage } from '@/common/api/apiError';
import type { ApiResponse } from '@/common/api/api.types';
import { pastorApi } from './pastorApi';
import type { PastorInfo, PastorRequest } from './pastorModel';

/****************************************************************************************************
 * hook method (state, 공통 상태 초기화)
 ****************************************************************************************************/

/**
 * 프로필 조회·저장·삭제 흐름과 로딩 및 작업 메시지를 관리한다.
 * 폼, 편집 모드 및 첨부 선택 상태는 Page에서 관리한다.
 */
export function usePastorProfile() {
  // info가 null인 것만으로는 미등록과 조회 전·실패를 구분할 수 없다.
  const [info, setInfo] = useState<PastorInfo | null>(null);
  // 미등록도 조회 성공에 해당하며, 조회 성공 후에만 편집할 수 있다.
  const [isProfileReady, setIsProfileReady] = useState(false);

  // 조회와 저장·삭제가 겹쳐도 두 작업이 모두 끝날 때까지 로딩을 유지한다.
  const [isLoadingProfile, setIsLoadingProfile] = useState(true);
  const [isSavingOrDeleting, setIsSavingOrDeleting] = useState(false);
  const loading = isLoadingProfile || isSavingOrDeleting;

  // 조회 오류와 저장·삭제 결과는 화면에서 서로 다른 위치에 표시한다.
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /****************************************************************************************************
   * tran/data method (조회, 저장, 삭제 API 연동)
   ****************************************************************************************************/

  // useCallback은 의존값이 같으면 함수 참조를 유지하며, 함수를 직접 실행하지는 않는다.

  /**
   * 프로필을 조회한다. 저장 후 조회 실패는 저장 실패와 구별해 안내한다.
   * @param options.afterSave 저장 후 재조회인지 여부
   * @returns success: 조회 성공, failed: 조회 실패, ignored: 더 최신 요청으로 결과 무시
   */
  const loadProfile = useCallback(async (options?: { afterSave: boolean }): Promise<'success' | 'failed' | 'ignored'> => {
    const loadId = ++latestLoadId.current;
    setIsLoadingProfile(true);
    setIsProfileReady(false);
    setLoadError(null);
    setError(null);
    try {
      const data = await pastorApi.getInfo();
      if (loadId !== latestLoadId.current) return 'ignored';
      setInfo(data);
      setIsProfileReady(true);
      return 'success';
    } catch (e) {
      if (loadId !== latestLoadId.current) return 'ignored';
      const message = getProfileErrorMessage(e, '조회 중 오류가 발생했습니다.');
      if (options?.afterSave) {
        setLoadError(`저장은 완료됐지만 저장 결과를 다시 조회하지 못했습니다. 다시 조회해 주세요. ${message}`);
      } else {
        setLoadError(message);
      }
      return 'failed';
    } finally {
      if (loadId === latestLoadId.current) setIsLoadingProfile(false);
    }
  }, []);

  /**
   * 프로필 존재 여부에 따라 등록/수정을 선택하고 저장 후 서버 결과를 다시 조회한다.
   * 저장 실패는 호출부로 전달하고, 저장 후 재조회 실패는 별도로 표시한다.
   * @param request 저장할 프로필 요청
   * @param files 신규 업로드 파일
   * @param deletedFileIds 수정 시 삭제할 기존 파일 ID
   */
  const saveProfile = useCallback(async (
    request: PastorRequest,
    files: File[] = [],
    deletedFileIds: Array<string | number> = []
  ) => {
    setIsSavingOrDeleting(true);
    setError(null);
    setSuccessMessage(null);
    try {
      if (info) {
        const updateRequest: PastorRequest = {
          ...request,
          deletedFileIds,
        };
        await pastorApi.setUpdate(updateRequest, files);
      } else {
        await pastorApi.setCreate(request, files);
      }
      const loadResult = await loadProfile({ afterSave: true });
      if (loadResult !== 'failed') {
        setSuccessMessage('담임목사 정보를 저장했습니다.');
      }
    } catch (e) {
      setError(getProfileErrorMessage(e, '저장 중 오류가 발생했습니다.'));
      throw e;
    } finally {
      setIsSavingOrDeleting(false);
    }
  }, [info, loadProfile]);

  /**
   * 등록된 프로필을 삭제하고 성공 시 조회 상태를 비운다.
   * 실패는 error에 반영하고 호출부로 전달해 편집 상태를 유지한다.
   */
  const removeProfile = useCallback(async () => {
    if (!info) {
      return;
    }

    setIsSavingOrDeleting(true);
    setError(null);
    setSuccessMessage(null);
    try {
      await pastorApi.delRemove();
      setInfo(null);
      setSuccessMessage('담임목사 정보를 삭제했습니다.');
    } catch (e) {
      setError(getProfileErrorMessage(e, '삭제 중 오류가 발생했습니다.'));
      throw e;
    } finally {
      setIsSavingOrDeleting(false);
    }
  }, [info]);

  const clearActionMessages = () => {
    setError(null);
    setSuccessMessage(null);
  };

  return {
    info,
    loading,
    isProfileReady,
    loadError,
    error,
    successMessage,
    loadProfile,
    saveProfile,
    removeProfile,
    clearActionMessages,
  };
}

function getProfileErrorMessage(error: unknown, fallbackMessage: string): string {
  // 서버 메시지가 없으면 HTTP 상태 코드 대신 업무별 기본 메시지를 표시한다.
  if (isAxiosError<ApiResponse<unknown>>(error)) {
    const serverMessage = error.response?.data?.message;
    if (typeof serverMessage !== 'string' || !serverMessage.trim()) {
      return fallbackMessage;
    }
  }
  return getApiErrorMessage(error, fallbackMessage);
}
