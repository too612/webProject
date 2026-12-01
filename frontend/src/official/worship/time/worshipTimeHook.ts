import { useCallback, useRef, useState } from 'react';
import { worshipTimeApi } from './worshipTimeApi';
import type { WorshipTimeItem } from './worshipTimeModel';

/**
 * 예배시간 목록의 조회·저장·삭제 상태를 관리한다.
 */
export function useWorshipTimeItems() {
  const [items, setItems] = useState<WorshipTimeItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loaded, setLoaded] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // 조회·저장·삭제 요청에 번호를 붙여 오래된 응답이 최신 상태를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  const loadWorshipTimeItems = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await worshipTimeApi.getWorshipTimeItems();
      if (loadId !== latestLoadId.current) return;
      setItems(data);
      setLoaded(true);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      const message = e instanceof Error && e.message.trim() ? e.message : '조회 중 오류가 발생했습니다.';
      setError(message);
      setItems([]);
      setLoaded(false);
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  const hasExistingData = items.length > 0;

  const saveWorshipTimeItems = useCallback(
    async (payload: WorshipTimeItem[]): Promise<void> => {
      const saveId = ++latestLoadId.current;
      setLoading(true);
      setError(null);
      try {
        // 기존 데이터가 있으면 수정, 없으면 등록으로 저장한다.
        if (hasExistingData) {
          await worshipTimeApi.setUpdate(payload);
        } else {
          await worshipTimeApi.setCreate(payload);
        }
        const refreshed = await worshipTimeApi.getWorshipTimeItems();
        if (saveId !== latestLoadId.current) return;
        setItems(refreshed);
      } catch (e) {
        // 더 최신 요청이 시작됐으면 이전 실패가 화면 오류를 덮어쓰지 않고 호출부에만 전달한다.
        if (saveId === latestLoadId.current) {
          const message = e instanceof Error && e.message.trim() ? e.message : '저장 중 오류가 발생했습니다.';
          setError(message);
        }
        throw e;
      } finally {
        if (saveId === latestLoadId.current) setLoading(false);
      }
    },
    [hasExistingData],
  );

  const removeWorshipTimeItems = useCallback(async (): Promise<void> => {
    const deleteId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      await worshipTimeApi.delRemove();
      if (deleteId !== latestLoadId.current) return;
      setItems([]);
    } catch (e) {
      if (deleteId === latestLoadId.current) {
        const message = e instanceof Error && e.message.trim() ? e.message : '삭제 중 오류가 발생했습니다.';
        setError(message);
      }
      throw e;
    } finally {
      if (deleteId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return {
    items,
    loading,
    loaded,
    error,
    loadWorshipTimeItems,
    saveWorshipTimeItems,
    removeWorshipTimeItems,
  };
}
