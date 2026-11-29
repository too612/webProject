import { useCallback, useRef, useState } from 'react';
import { getApiErrorMessage } from '@/common/api/apiError';
import { peopleApi } from './peopleApi';
import type { PeopleContent } from './peopleModel';

export function usePeopleContent() {
  const [peopleContent, setPeopleContent] = useState<PeopleContent | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const latestLoadId = useRef(0);

  const loadPeopleContent = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await peopleApi.getPeopleContent();
      if (loadId === latestLoadId.current) setPeopleContent(data);
    } catch (e) {
      if (loadId === latestLoadId.current) {
        setError(getApiErrorMessage(e, '조회 중 오류가 발생했습니다.'));
      }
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