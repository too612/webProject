import { useCallback, useRef, useState } from 'react';
import { getApiErrorMessage } from '@/common/api/apiError';
import { peopleApi } from './peopleApi';
import type { PeopleContent } from './peopleModel';

/**
 * 인물 소개 조회 상태를 관리한다. 조회 실패 시 이미 표시한 값은 지우지 않고 오류만 안내한다.
 */
export function usePeopleContent() {
  const [peopleContent, setPeopleContent] = useState<PeopleContent | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /**
   * 인물 소개 내용을 조회한다.
   */
  const loadPeopleContent = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await peopleApi.getPeopleContent();
      if (loadId !== latestLoadId.current) return;
      setPeopleContent(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      setError(getApiErrorMessage(e, '조회 중 오류가 발생했습니다.'));
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return {
    peopleContent,
    loading,
    error,
    loadPeopleContent,
  };
}
