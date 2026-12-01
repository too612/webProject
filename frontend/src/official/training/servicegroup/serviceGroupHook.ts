import { useCallback, useRef, useState } from 'react';
import { serviceGroupApi } from './serviceGroupApi';
import type { ServiceGroupContent } from './serviceGroupModel';

/**
 * 봉사팀 등록 내용 조회 상태를 관리한다. 미등록(`null`)과 조회 실패를 구분해 화면이 안내를 고를 수 있게 한다.
 */
export function useServiceGroupContent() {
  const [serviceGroupContent, setServiceGroupContent] = useState<ServiceGroupContent | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /**
   * 봉사팀 내용을 조회한다. 실패 시 기존 조회 결과는 유지하고 오류만 안내한다.
   */
  const loadServiceGroupContent = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await serviceGroupApi.getServiceGroupContent();
      if (loadId !== latestLoadId.current) return;
      setServiceGroupContent(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      const message = e instanceof Error && e.message.trim() ? e.message : '조회 중 오류가 발생했습니다.';
      setError(message);
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return {
    serviceGroupContent,
    loading,
    error,
    loadServiceGroupContent,
  };
}
