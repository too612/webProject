import { useCallback, useRef, useState } from 'react';
import { liveApi } from './liveApi';
import type { LiveItem } from './liveModel';

/**
 * 예배 구분별 온라인 예배 영상 목록의 조회 상태를 관리한다.
 */
export function useLiveItems() {
  const [items, setItems] = useState<LiveItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 탭을 빠르게 전환해도 최신 조회 응답만 목록에 반영한다.
  const latestLoadId = useRef(0);

  const loadLiveItems = useCallback(async (category: string) => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await liveApi.getLiveItems(category);
      if (loadId !== latestLoadId.current) return;
      setItems(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      const message = e instanceof Error && e.message.trim() ? e.message : '조회 중 오류가 발생했습니다.';
      setError(message);
      setItems([]);
    } finally {
      if (loadId === latestLoadId.current) {
        setLoading(false);
      }
    }
  }, []);

  return {
    items,
    loading,
    error,
    loadLiveItems,
  };
}
