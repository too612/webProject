/**
 * File Name   : eventcalendarHook
 * Description : 행사달력 화면 상태 및 유스케이스 훅
 */

import { useCallback, useEffect, useRef, useState } from "react";
import { eventCalendarApi } from "./eventcalendarApi";
import type {
  ChurchEvent,
  ChurchEventCategory,
  ChurchEventRequest,
} from "./eventcalendarModel";

/****************************************************************************************************
 * hook method (state, 공통 상태 초기화)
 ****************************************************************************************************/

/**
 * 행사 일정과 구분값의 조회·저장·삭제 상태를 관리한다.
 */
export function useEventCalendar() {
  const [events, setEvents] = useState<ChurchEvent[]>([]);
  const [categories, setCategories] = useState<ChurchEventCategory[]>([]);
  // 첫 진입부터 조회 중임을 알리기 위해 로딩을 참으로 시작한다.
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /****************************************************************************************************
   * tran/data method (조회, 저장, 삭제 API 연동)
   ****************************************************************************************************/

  /**
   * 행사 일정과 구분값을 조회한다. 실패 시 기존 조회 결과는 유지하고 오류만 안내한다.
   */
  const loadAll = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const [eventList, categoryList] = await Promise.all([
        eventCalendarApi.getList(),
        eventCalendarApi.getCategoryList(),
      ]);
      if (loadId !== latestLoadId.current) return;
      setEvents(eventList);
      setCategories(categoryList);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      setError(getErrorMessage(e, "조회 중 오류가 발생했습니다."));
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  /**
   * 행사 일정을 저장한다. 실패 시 오류를 안내하고 호출한 다이얼로그가 폼을 유지하도록 다시 던진다.
   */
  const saveEvent = useCallback(
    async (request: ChurchEventRequest) => {
      setError(null);
      try {
        if (request.eventKey) {
          await eventCalendarApi.setUpdate(request.eventKey, request);
        } else {
          await eventCalendarApi.setCreate(request);
        }
      } catch (e) {
        setError(getErrorMessage(e, "저장 중 오류가 발생했습니다."));
        throw e;
      }
      await loadAll();
    },
    [loadAll],
  );

  /**
   * 행사 일정을 삭제한다. 실패 시 오류를 안내하고 호출한 다이얼로그가 폼을 유지하도록 다시 던진다.
   */
  const removeEvent = useCallback(
    async (eventKey: string) => {
      setError(null);
      try {
        await eventCalendarApi.delRemove(eventKey);
      } catch (e) {
        setError(getErrorMessage(e, "삭제 중 오류가 발생했습니다."));
        throw e;
      }
      await loadAll();
    },
    [loadAll],
  );

  return {
    events,
    categories,
    loading,
    error,
    loadAll,
    saveEvent,
    removeEvent,
  };
}

/**
 * 화면에 표시할 오류 메시지를 고른다.
 * @param error 발생한 오류
 * @param fallbackMessage 오류 메시지가 없을 때 사용할 문구
 */
function getErrorMessage(error: unknown, fallbackMessage: string): string {
  return error instanceof Error && error.message.trim() ? error.message : fallbackMessage;
}
