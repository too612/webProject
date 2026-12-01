import { useCallback, useRef, useState } from "react";
import { getApiErrorMessage } from "@/common/api/apiError";
import { contributionApi } from "./contributionApi";
import type { ContributionInfo } from "./contributionModel";

/**
 * 헌금 안내 조회 상태를 관리한다. 조회 실패 시 이미 표시한 값은 지우지 않고 오류만 안내한다.
 */
export function useContributionInfo() {
  const [info, setInfo] = useState<ContributionInfo | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  const loadInfo = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await contributionApi.getInfo();
      if (loadId !== latestLoadId.current) return;
      setInfo(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      setError(getApiErrorMessage(e, "조회 중 오류가 발생했습니다."));
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return {
    info,
    loading,
    error,
    loadInfo,
  };
}
