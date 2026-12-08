import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { ArticleList } from "../../../common/article";
import { Button, CountryFlag, DetailPageShell } from "../../../common/ui";
import { useMissionContent } from "./missionHook";
import { DEFAULT_MISSION_CONTENT } from "./missionModel";
import { OfficialAction } from "../../officialPermission";

/**
 * 선교지소식 조회 화면
 */
export default function MissionPage() {
  const { missionContent, loading, error, loadMissionContent } =
    useMissionContent();

  useEffect(() => {
    loadMissionContent();
  }, [loadMissionContent]);

  const content = missionContent
    ? { ...DEFAULT_MISSION_CONTENT, ...missionContent }
    : DEFAULT_MISSION_CONTENT;
  const missionaries = content.missionaries;
  const [selectedGroupKey, setSelectedGroupKey] = useState<string>("");

  // 조회 결과에 없는 선택은 첫 선교사로 대체해 별도 동기화 효과 없이 같은 결과를 만든다.
  const activeGroupKey = missionaries.some(
    (item) => item.groupKey === selectedGroupKey,
  )
    ? selectedGroupKey
    : missionaries.length > 0
      ? missionaries[0].groupKey
      : "";

  const selectedMissionary = useMemo(
    () =>
      missionaries.find((item) => item.groupKey === activeGroupKey) ?? null,
    [missionaries, activeGroupKey],
  );

  const listQueryParams = useMemo(
    () =>
      activeGroupKey
        ? { metadataKey: "groupKey", metadataValue: activeGroupKey }
        : undefined,
    [activeGroupKey],
  );

  const writeUrl = activeGroupKey
    ? `/news/mission/write?groupKey=${encodeURIComponent(activeGroupKey)}`
    : "/news/mission/write";

  return (
    <DetailPageShell>
      {loading && !missionContent && (
        <div className="py-4 text-center text-sm text-slate-500">
          불러오는 중입니다.
        </div>
      )}
      {error && (
        <div className="flex flex-wrap items-center justify-between gap-3 border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
          <span>{error}</span>
          <button type="button" onClick={loadMissionContent} className="shrink-0 border border-red-300 bg-white px-3 py-1 text-xs font-semibold text-red-700 hover:bg-red-100">
            다시 시도
          </button>
        </div>
      )}

      {missionContent && !error && (
        <>
          <div>
            <h3 className="mb-3 text-sm font-semibold uppercase tracking-wider text-slate-500">
              선교사 현황 (총 {missionaries.length}가정)
            </h3>
            {missionaries.length === 0 && (
              <div className="border border-slate-200 bg-white py-8 text-center text-sm text-slate-500">
                등록된 선교사가 없습니다.
              </div>
            )}
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
              {missionaries.map((missionary) => {
                const groupButtonClassName = `rounded-lg border bg-slate-50 p-4 text-left transition-colors ${activeGroupKey === missionary.groupKey ? "border-brand-primary bg-brand-primary/5" : "border-slate-200 hover:border-brand-primary/30"}`;
                return (
                  <button type="button" key={missionary.groupKey} onClick={() => setSelectedGroupKey(missionary.groupKey)} className={groupButtonClassName}>
                    <div className="flex items-center gap-2">
                      <CountryFlag code={missionary.countryFlag} alt={missionary.country} className="h-[17px] w-auto rounded-[2px] shadow-sm" />
                      <h4 className="text-sm font-bold text-brand-dark">
                        {missionary.country}
                      </h4>
                    </div>
                    <p className="mt-2 text-xs text-gray-700">
                      {missionary.missionaryName}
                    </p>
                    <div className="mt-2 flex items-center gap-2 text-xs text-slate-400">
                      <span>파송 {missionary.sentYear}년</span>
                    </div>
                    <p className="mt-2 text-xs leading-relaxed text-gray-500">
                      {missionary.description}
                    </p>
                  </button>
                );
              })}
            </div>
          </div>

          <section className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="text-lg font-extrabold text-brand-dark md:text-xl">
                  활동 갤러리
                </h3>
                <p className="mt-1 text-xs text-slate-600 md:text-sm">
                  {selectedMissionary
                    ? `${selectedMissionary.country} · ${selectedMissionary.missionaryName}`
                    : "카드를 선택하면 해당 그룹 갤러리가 표시됩니다."}
                </p>
              </div>
              <OfficialAction programId="PROGRAM_MISSION" action="CREATE"><Button asChild>
                <Link to={writeUrl}>이미지 등록</Link>
              </Button></OfficialAction>
            </div>

            <div className="border border-slate-200 bg-white p-5 md:p-6">
              {activeGroupKey ? (
                <ArticleList key={activeGroupKey} menuKey="MISSION_GALLERY" templateCode="MISSION_GALLERY" basePath="/news/mission" embedded queryParams={listQueryParams} />
              ) : (
                <div className="py-8 text-center text-sm text-slate-500">
                  등록된 선교사가 없습니다.
                </div>
              )}
            </div>
          </section>
        </>
      )}
    </DetailPageShell>
  );
}
