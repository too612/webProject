/**
 * File Name   : missionHook
 * Description : 선교지소식 화면 조회 상태 및 유스케이스 훅
 */

import { useCallback, useRef, useState } from "react";
import { missionApi } from "./missionApi";
import type { MissionContent } from "./missionModel";

/**
 * 선교지소식 화면 데이터를 조회하고 로딩·오류·재시도 상태를 관리한다.
 */
export function useMissionContent() {
  const [missionContent, setMissionContent] = useState<MissionContent | null>(null);
  // 첫 진입부터 조회 중임을 알리기 위해 로딩을 참으로 시작한다.
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 조회 요청에 번호를 붙여 오래된 응답이 최신 결과를 덮어쓰지 않게 한다.
  const latestLoadId = useRef(0);

  /**
   * 선교지소식 내용을 조회한다. 실패 시 기존 조회 결과는 유지하고 오류만 안내한다.
   */
  const loadMissionContent = useCallback(async () => {
    const loadId = ++latestLoadId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await missionApi.getMissionContent();
      if (loadId !== latestLoadId.current) return;
      setMissionContent(data);
    } catch (e) {
      if (loadId !== latestLoadId.current) return;
      const message = e instanceof Error && e.message.trim() ? e.message : "조회 중 오류가 발생했습니다.";
      setError(message);
    } finally {
      if (loadId === latestLoadId.current) setLoading(false);
    }
  }, []);

  return { missionContent, loading, error, loadMissionContent };
}
