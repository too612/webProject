import { useCallback, useRef, useState } from 'react';
import { outreachApi } from './outreachApi';
import type { OutreachContent } from './outreachModel';

/**
 * 아웃리치 화면 데이터를 조회하고 로딩·오류·재시도 상태를 관리한다.
 */
export function useOutreachContent() {
  const [outreachContent, setOutreachContent] = useState<OutreachContent | null>(null);
  // 첫 진입부터 조회 중임을 알리기 위해 로딩을 참으로 시작한다.
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /**
   * 아웃리치 내용을 조회한다. 실패 시 기존 조회 결과는 유지하고 오류만 안내한다.
   */
  const loadOutreachContent = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await outreachApi.getOutreachContent();
      if (loadId !== latestLoadId.current) return;
      setOutreachContent(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      const message = e instanceof Error && e.message.trim() ? e.message : '조회 중 오류가 발생했습니다.';
      setError(message);
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return { outreachContent, loading, error, loadOutreachContent };
}
