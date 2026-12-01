/**
 * File Name   : historyHook
 * Description : 연혁 조회·저장·삭제 상태와 유스케이스 관리
 */

import { useCallback, useRef, useState } from "react";
import { historyApi } from "./historyApi";
import type { HistoryContent, HistoryRequest } from "./historyModel";

type HistoryLoadResult = "success" | "failed" | "ignored";

/****************************************************************************************************
 * hook method (공통 상태 초기화)
 ****************************************************************************************************/

/**
 * 연혁 서버 데이터와 작업 진행·결과 메시지를 관리한다.
 * 편집 중인 연도·사건 값과 첨부 선택은 화면에서 관리한다.
 */
export function useHistoryContent() {
  // 조회 성공 여부는 내용이 비어 있는 상태와 조회 전·실패 상태를 구분한다.
  const [historyContent, setHistoryContent] = useState<HistoryContent | null>(null);
  const [isHistoryReady, setIsHistoryReady] = useState(false);
  const [hasHistorySnapshot, setHasHistorySnapshot] = useState(false);

  // 조회와 저장·삭제 중 하나가 진행되는 동안 로딩 상태를 유지한다.
  const [isLoadingHistory, setIsLoadingHistory] = useState(true);
  const [isSavingOrDeleting, setIsSavingOrDeleting] = useState(false);
  const loading = isLoadingHistory || isSavingOrDeleting;

  // 조회 오류와 저장·삭제 결과를 분리해 각 화면에서 적절한 위치에 표시한다.
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // 오래된 조회 응답이 최신 상태를 덮어쓰거나 로딩을 종료하지 않게 한다.
  const latestLoadId = useRef(0);

  // 등록·수정 선택에 쓰는 기존 조회 결과 보유 여부
  const hasExistingData = Boolean(
    historyContent && historyContent.timeline.length > 0,
  );

  /****************************************************************************************************
   * tran/data method (조회, 저장, 삭제 API 연동)
   ****************************************************************************************************/

  /**
   * 연혁을 조회한다. 저장 직후 재조회 실패는 저장 실패와 구별해 안내한다.
   * @param options.afterSave 저장 완료 후 재조회인지 여부
   * @returns 조회 성공, 실패, 또는 더 최신 요청에 의해 무시된 상태
   */
  const loadHistoryContent = useCallback(
    async (options?: { afterSave?: boolean }): Promise<HistoryLoadResult> => {
      const loadId = ++latestLoadId.current;
      setIsLoadingHistory(true);
      setIsHistoryReady(false);
      setLoadError(null);
      setError(null);

      try {
        const data = await historyApi.getHistoryContent();
        if (loadId !== latestLoadId.current) return "ignored";

        setHistoryContent(data);
        setIsHistoryReady(true);
        setHasHistorySnapshot(true);
        return "success";
      } catch (loadFailure) {
        if (loadId !== latestLoadId.current) return "ignored";

        const message =
          loadFailure instanceof Error
            ? loadFailure.message
            : "연혁 조회 중 오류가 발생했습니다.";
        setLoadError(
          options?.afterSave
            ? `저장은 완료됐지만 연혁을 다시 조회하지 못했습니다. 다시 조회해 주세요. ${message}`
            : message,
        );
        return "failed";
      } finally {
        if (loadId === latestLoadId.current) {
          setIsLoadingHistory(false);
        }
      }
    },
    [],
  );

  /**
   * 데이터 존재 여부에 따라 등록·수정을 선택하고 저장 후 서버 값을 다시 조회한다.
   * 저장 실패는 호출부로 전달하며, 저장 후 조회 실패는 별도 조회 오류로 표시한다.
   * @param request 저장할 연혁과 삭제할 첨부 ID
   */
  const saveHistoryContent = useCallback(
    async (request: HistoryRequest): Promise<void> => {
      if (!isHistoryReady) {
        throw new Error("연혁을 먼저 불러와 주세요.");
      }

      setIsSavingOrDeleting(true);
      setError(null);
      setLoadError(null);
      setSuccessMessage(null);

      try {
        if (hasExistingData) {
          await historyApi.setUpdate(request);
        } else {
          await historyApi.setCreate(request);
        }

        const loadResult = await loadHistoryContent({ afterSave: true });
        if (loadResult !== "failed") {
          setSuccessMessage("연혁 정보를 저장했습니다.");
        }
      } catch (saveFailure) {
        const message =
          saveFailure instanceof Error
            ? saveFailure.message
            : "연혁 저장 중 오류가 발생했습니다.";
        // 저장 응답이 불확실할 수 있으므로 재조회 전까지 후속 저장을 막는다.
        setIsHistoryReady(false);
        setError(message);
        throw saveFailure;
      } finally {
        setIsSavingOrDeleting(false);
      }
    },
    [hasExistingData, isHistoryReady, loadHistoryContent],
  );

  /**
   * 현재 요청 범위의 연혁을 삭제하고 성공 시 화면 데이터를 비운다.
   * 삭제 실패는 호출부로 전달해 편집 화면과 입력값을 유지한다.
   */
  const removeHistoryContent = useCallback(async (): Promise<void> => {
    if (!isHistoryReady) {
      throw new Error("연혁을 먼저 불러와 주세요.");
    }

    // 삭제가 진행되는 동안 먼저 시작한 조회가 삭제 전 데이터를 되살리지 않게 한다.
    latestLoadId.current += 1;
    setIsLoadingHistory(false);
    setIsSavingOrDeleting(true);
    setError(null);
    setLoadError(null);
    setSuccessMessage(null);

    try {
      await historyApi.delRemove();
      setHistoryContent(null);
      setIsHistoryReady(true);
      setHasHistorySnapshot(true);
      setSuccessMessage("연혁 정보를 삭제했습니다.");
    } catch (deleteFailure) {
      const message =
        deleteFailure instanceof Error
          ? deleteFailure.message
          : "연혁 삭제 중 오류가 발생했습니다.";
      setError(message);
      throw deleteFailure;
    } finally {
      setIsSavingOrDeleting(false);
    }
  }, [isHistoryReady]);

  return {
    historyContent,
    loading,
    isHistoryReady,
    hasHistorySnapshot,
    loadError,
    error,
    successMessage,
    loadHistoryContent,
    saveHistoryContent,
    removeHistoryContent,
  };
}
