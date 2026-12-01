import { useEffect, useState } from "react";
import { ChevronRight, CircleCheck, LayoutGrid, Users } from "lucide-react";
import { cn } from "@/lib/utils";
import {
  AsyncFeedback,
  Button,
  Dialog,
  DetailPageShell,
} from "@/common/ui";
import { useCellGroupContent } from "./cellGroupHook";
import CellGroupPageWrite from "./cellGroupPageWrite";
import {
  DEFAULT_CELL_GROUP_CONTENT,
  getCellGroupCategory,
  getCellGroupTitle,
  resolveCellGroupImageUrl,
} from "./cellGroupModel";
import type { CellGroup } from "./cellGroupModel";

function CellGroupPhoto({ group }: Readonly<{ group: CellGroup }>) {
  const imageUrl = resolveCellGroupImageUrl(group);
  return imageUrl ? (
    <img
      src={imageUrl}
      alt={`${getCellGroupTitle(group)} 대표 이미지`}
      draggable={false}
      className="h-full w-full object-cover"
    />
  ) : (
    <div
      role="img"
      aria-label={`${getCellGroupTitle(group)} 이미지 없음`}
      className="flex h-full w-full items-center justify-center bg-slate-100"
    >
      <Users aria-hidden="true" className="h-8 w-8 text-slate-400" />
    </div>
  );
}

export default function CellGroupPageView() {
  const { cellGroupContent, loading, error, loadCellGroupContent } =
    useCellGroupContent();
  const [selectedGroupIndex, setSelectedGroupIndex] = useState<number | null>(null);
  const [activeCategoryCode, setActiveCategoryCode] = useState<string | null>(null);
  const content = cellGroupContent ?? DEFAULT_CELL_GROUP_CONTENT;
  const selectedGroup = selectedGroupIndex === null
    ? null
    : (content.groups[selectedGroupIndex] ?? null);
  const filteredGroups = content.groups
    .map((group, index) => ({ group, index }))
    .filter(({ group }) => activeCategoryCode === null || group.categoryCode === activeCategoryCode);
  const categoryOptions = [
    { code: null, name: "전체", count: content.groups.length },
    ...content.categories.map((category) => ({
      ...category,
      count: content.groups.filter((group) => group.categoryCode === category.code).length,
    })),
  ];
  const activeCategoryName = categoryOptions.find((option) => option.code === activeCategoryCode)?.name ?? "전체";

  useEffect(() => {
    loadCellGroupContent();
  }, [loadCellGroupContent]);

  useEffect(() => {
    if (selectedGroupIndex !== null && selectedGroupIndex >= content.groups.length) {
      setSelectedGroupIndex(null);
    }
  }, [content.groups.length, selectedGroupIndex]);

  useEffect(() => {
    if (activeCategoryCode !== null && !content.categories.some((category) => category.code === activeCategoryCode)) {
      setActiveCategoryCode(null);
    }
  }, [activeCategoryCode, content.categories]);

  return (
    <DetailPageShell contentClassName="space-y-5">
      <AsyncFeedback
        loading={loading}
        loadingMessage="셀가족 공동체 정보를 불러오는 중..."
        error={error ?? ""}
        onRetry={() => void loadCellGroupContent()}
      />

      {!loading && !error && (
        <>
          <div className="rounded-2xl border border-slate-200 bg-slate-50/70 p-3 sm:p-5">
            <div className="mb-3 flex items-center gap-2 px-1 text-sm font-semibold text-brand-dark">
              <Users aria-hidden="true" className="h-4 w-4 text-brand-primary" />
              공동체 선택
            </div>
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4 sm:gap-3" role="group" aria-label="공동체 분류">
              {categoryOptions.map((option) => {
                const isActive = activeCategoryCode === option.code;
                const Icon = option.code === null ? LayoutGrid : Users;
                return (
                  <button
                    key={option.code === null ? "all" : `category-${option.code}`}
                    type="button"
                    aria-label={`${option.name} ${option.count}개 셀`}
                    aria-pressed={isActive}
                    onClick={() => setActiveCategoryCode(option.code)}
                    className={cn(
                      "min-w-0 rounded-xl border p-3 text-left transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary focus-visible:ring-offset-2 sm:p-4",
                      isActive
                        ? "border-brand-primary bg-brand-primary/5 shadow-sm ring-1 ring-brand-primary"
                        : "border-slate-200 bg-white hover:border-brand-primary/50 hover:bg-brand-primary/5",
                    )}
                  >
                    <span className="flex items-center justify-between gap-2">
                      <Icon aria-hidden="true" className={cn("h-4 w-4 shrink-0", isActive ? "text-brand-primary" : "text-slate-400")} />
                      {isActive && <CircleCheck aria-hidden="true" className="h-4 w-4 shrink-0 text-brand-primary" />}
                    </span>
                    <span className={cn("mt-3 block break-words text-sm font-semibold", isActive ? "text-brand-primary" : "text-slate-700")}>
                      {option.name}
                    </span>
                    <span className="mt-1 block text-xl font-bold tabular-nums text-brand-dark">
                      {option.count}<span className="ml-1 text-xs font-normal text-slate-500">개 셀</span>
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          <p aria-live="polite" className="text-sm text-slate-600">
            <span className="font-semibold text-brand-dark">{activeCategoryName}</span>
            <span className="mx-2 text-slate-300" aria-hidden="true">·</span>
            {filteredGroups.length}개의 셀
          </p>
          {filteredGroups.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 px-4 py-12 text-center text-sm text-slate-500">
              조건에 맞는 셀을 찾지 못했습니다.
            </div>
          ) : (
            <div className="grid grid-cols-1 gap-5 md:grid-cols-2 xl:grid-cols-3">
              {filteredGroups.map(({ group, index }) => (
                <article
                  key={`${group.deptCode || group.subtitle || group.title}-${index}`}
                  className="group flex flex-col overflow-hidden border border-slate-200 bg-white transition-colors hover:border-brand-primary/40 hover:shadow-panel"
                >
                  <div className="aspect-[16/9] w-full overflow-hidden bg-slate-100">
                    <CellGroupPhoto group={group} />
                  </div>

                  <div className="flex flex-1 flex-col gap-3 px-5 py-4">
                    <div className="space-y-1 text-center">
                      <p className="text-xs font-medium text-brand-primary">{getCellGroupCategory(group)}</p>
                      <h3 className="text-lg font-bold text-brand-dark">{getCellGroupTitle(group)}</h3>
                      <p className="line-clamp-2 min-h-10 text-sm text-slate-500">{group.description}</p>
                    </div>
                    <div className="mt-auto border-t border-slate-100 pt-3">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        className="w-full justify-center border-brand-primary/40 text-brand-primary hover:bg-brand-primary/5"
                        onClick={() => setSelectedGroupIndex(index)}
                      >
                        모임 둘러보기
                        <ChevronRight aria-hidden="true" className="h-[18px] w-[18px]" />
                      </Button>
                    </div>
                  </div>
                </article>
              ))}
            </div>
          )}
        </>
      )}

      <Dialog
        open={selectedGroup !== null}
        onOpenChange={(open) => {
          if (!open) setSelectedGroupIndex(null);
        }}
      >
        {selectedGroup && (
          <CellGroupPageWrite group={selectedGroup} showGalleryPreview={selectedGroupIndex === 0} />
        )}
      </Dialog>
    </DetailPageShell>
  );
}

