/**
 * File Name   : officialIndexHook
 * Description : 공식 홈 화면 조회 상태 및 유스케이스 훅
 */

import { useCallback, useRef, useState } from "react";
import { officialIndexApi } from "./officialIndexApi";
import { EMPTY_OFFICIAL_INDEX_DATA, type OfficialIndexData } from "./officialIndexModel";

/**
 * 공식 홈 데이터를 조회하고 로딩·오류·재시도 상태를 관리한다.
 */
export function useOfficialIndexData() {
  const [indexData, setIndexData] = useState<OfficialIndexData>(EMPTY_OFFICIAL_INDEX_DATA);
  // 첫 진입부터 조회 중임을 알리기 위해 로딩을 참으로 시작한다.
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /**
   * 공식 홈 데이터를 조회한다. 실패해도 화면은 빈 섹션으로 유지하고 오류만 안내한다.
   * @returns success: 조회 성공, failed: 조회 실패, ignored: 더 최신 요청으로 결과 무시
   */
  const loadIndexData = useCallback(async (): Promise<"success" | "failed" | "ignored"> => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await officialIndexApi.getInfo();
      if (loadId !== latestLoadId.current) return "ignored";
      setIndexData(data);
      return "success";
    } catch (e) {
      if (loadId !== latestLoadId.current) return "ignored";
      const message = e instanceof Error && e.message.trim() ? e.message : "메인 화면 정보를 불러오지 못했습니다.";
      setError(message);
      setIndexData(EMPTY_OFFICIAL_INDEX_DATA);
      return "failed";
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return {
    indexData,
    loading,
    error,
    loadIndexData,
  };
}
