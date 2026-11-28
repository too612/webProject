/**
 * File Name   : historyPageView
 * Description : 연혁 조회 화면
 */

import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AsyncFeedback, Button, DetailPageShell } from "../../../common/ui";
import { useAuthPermission } from "../../../common/auth/authPermission";
import { useHistoryContent } from "./historyHook";
import { getHistoryRangeTabs, toYearNumber } from "./historyModel";

/****************************************************************************************************
 * component method (조회 상태 및 기간 필터 준비)
 ****************************************************************************************************/

/**
 * 연혁 조회 결과를 기간별로 탐색하고, 권한이 있는 사용자에게 편집 진입점을 제공한다.
 * API 요청 상태는 useHistoryContent, 연도 변환과 기간 탭은 historyModel에 위임한다.
 */
export default function HistoryPageView() {
  const navigate = useNavigate();
  const {
    historyContent,
    loading,
    isHistoryReady,
    loadError,
    loadHistoryContent,
  } = useHistoryContent();
  const { hasAction } = useAuthPermission("PROGRAM_HOME");
  const canEdit = hasAction("edit");
  const [activeRangeKey, setActiveRangeKey] = useState("all");

  /**************************************************************************************************
   * initial/lifecycle method (화면 진입 및 조회 결과 반영)
   **************************************************************************************************/

  // 화면에 진입할 때 연혁을 조회한다. 실패 시 조회 피드백에서 재시도할 수 있다.
  useEffect(() => {
    loadHistoryContent();
  }, [loadHistoryContent]);

  /**************************************************************************************************
   * tran/data method (기간 탭 및 표시 연혁 계산)
   **************************************************************************************************/

  const content = historyContent ?? { timeline: [] };
  const rangeTabs = useMemo(
    () => getHistoryRangeTabs(content.timeline),
    [content.timeline],
  );
  const activeRange =
    rangeTabs.find((range) => range.key === activeRangeKey) ?? rangeTabs[0];
  const filteredTimeline = useMemo(
    () =>
      content.timeline.filter((item) => {
        const year = toYearNumber(item.year);
        return year === null
          ? activeRange.key === "all"
          : activeRange.matchYear(year);
      }),
    [activeRange, content.timeline],
  );

  // 연도 데이터에 존재하지 않는 기간을 선택한 상태가 남지 않게 보정한다.
  useEffect(() => {
    if (!rangeTabs.some((range) => range.key === activeRangeKey)) {
      setActiveRangeKey("all");
    }
  }, [activeRangeKey, rangeTabs]);

  /**************************************************************************************************
   * render method (조회 상태, 기간 탐색 및 연혁 표시)
   **************************************************************************************************/

  return (
    <DetailPageShell
      actions={
        canEdit && (
          <Button
            variant="outline"
            onClick={() => navigate("/about/history/write")}
            className="shrink-0"
          >
            편집
          </Button>
        )
      }
    >
      <AsyncFeedback
        loading={loading && !isHistoryReady}
        loadingMessage="연혁 정보를 불러오는 중..."
        error={loadError ?? ""}
        onRetry={() => {
          void loadHistoryContent();
        }}
      />

      {isHistoryReady && (
        <div className="space-y-4 rounded-none border border-slate-100 bg-slate-50/70 p-5 md:p-6">
          <nav aria-label="연혁 기간">
            <ul className="grid w-full grid-cols-2 gap-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
              {rangeTabs.map((range) => {
                const isActive = range.key === activeRange.key;
                return (
                  <li key={range.key} className="w-full">
                    <button
                      type="button"
                      onClick={() => setActiveRangeKey(range.key)}
                      aria-pressed={isActive}
                      className={`w-full border px-3 py-2.5 text-sm font-medium transition-colors ${
                        isActive
                          ? "border-brand-primary bg-brand-primary text-white"
                          : "border-slate-200 bg-white text-slate-700 hover:border-slate-300 hover:bg-slate-50"
                      }`}
                    >
                      {range.label}
                    </button>
                  </li>
                );
              })}
            </ul>
          </nav>

          <div className="space-y-3">
            {filteredTimeline.map((item, yearIndex) => (
              <section
                key={item.historyId ?? `${item.year}-${yearIndex}`}
                className="border border-slate-200 bg-white p-4 md:p-5"
              >
                <div className="grid grid-cols-1 gap-3 md:grid-cols-[120px_minmax(0,1fr)] md:gap-5">
                  <h2 className="text-lg font-bold leading-none text-brand-primary md:text-xl">
                    {item.year}
                  </h2>
                  <div className="space-y-3">
                    {item.events.map((event, eventIndex) => (
                      <article
                        key={event.eventId ?? `${item.year}-${event.date}-${eventIndex}`}
                        className="space-y-2 border-t border-slate-100 pt-3 first:border-t-0 first:pt-0"
                      >
                        <p className="text-sm leading-relaxed text-gray-700">
                          <strong className="mr-2 font-bold text-slate-900">
                            {event.date}
                          </strong>
                          <span>{event.description}</span>
                        </p>
                        {event.images && event.images.length > 0 && (
                          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                            {event.images.map((imagePath, imageIndex) => (
                              <img
                                key={`${imagePath}-${imageIndex}`}
                                src={imagePath}
                                alt={`${item.year} ${event.date} 연혁 사진`}
                                className="h-40 w-full border border-slate-200 bg-slate-100 object-cover"
                              />
                            ))}
                          </div>
                        )}
                      </article>
                    ))}
                  </div>
                </div>
              </section>
            ))}
            {filteredTimeline.length === 0 && (
              <div className="border border-dashed border-slate-300 bg-white px-4 py-8 text-center text-sm text-slate-500">
                선택한 기간에 표시할 연혁 데이터가 없습니다.
              </div>
            )}
          </div>
        </div>
      )}
    </DetailPageShell>
  );
}
