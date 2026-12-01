import { useEffect, useState } from "react";
import {
  Bus,
  ChevronRight,
  HandHeart,
  Megaphone,
  Music,
  UsersRound,
  Wallet,
  type LucideIcon,
} from "lucide-react";
import {
  AsyncFeedback,
  Button,
  Dialog,
  DetailPageShell,
} from "@/common/ui";
import { useServiceGroupContent } from "./serviceGroupHook";
import ServiceGroupPageWrite from "./serviceGroupPageWrite";
import {
  DEFAULT_SERVICE_GROUP_CONTENT,
  resolveServiceGroupImageUrl,
} from "./serviceGroupModel";
import type { ServiceGroup } from "./serviceGroupModel";

const DEPARTMENT_ICON_BY_DEPT_CODE: Record<string, LucideIcon> = {
  D000003: Wallet,
  D000004: Megaphone,
  D000005: Bus,
  D000006: HandHeart,
  D000007: UsersRound,
  D000008: Music,
};

function renderPhoto(
  imageUrl: string | undefined,
  icon: LucideIcon,
  label: string,
) {
  const Icon = icon;

  if (imageUrl) {
    return (
      <img
        src={imageUrl}
        alt={label}
        draggable={false}
        className="h-full w-full object-cover"
      />
    );
  }

  return (
    <div
      role="img"
      aria-label={`${label} 이미지 없음`}
      className="flex h-full w-full items-center justify-center bg-[linear-gradient(135deg,#f8fafc_0%,#e2e8f0_100%)]"
    >
      <Icon aria-hidden="true" className="h-8 w-8 text-slate-400" />
    </div>
  );
}

function getGroupLeader(group: ServiceGroup): string | undefined {
  return group.leaderName || group.pastorName || group.elderName || undefined;
}

export default function ServiceGroupPageView() {
  const { serviceGroupContent, loading, error, loadServiceGroupContent } =
    useServiceGroupContent();
  const [selectedGroupIndex, setSelectedGroupIndex] = useState<number | null>(
    null,
  );

  useEffect(() => {
    loadServiceGroupContent();
  }, [loadServiceGroupContent]);

  const content = serviceGroupContent ?? DEFAULT_SERVICE_GROUP_CONTENT;
  const selectedGroup =
    selectedGroupIndex === null
      ? null
      : (content.groups[selectedGroupIndex] ?? null);
  const isDetailOpen = selectedGroup !== null;

  useEffect(() => {
    if (
      selectedGroupIndex !== null &&
      selectedGroupIndex >= content.groups.length
    ) {
      setSelectedGroupIndex(null);
    }
  }, [content.groups.length, selectedGroupIndex]);

  return (
    <DetailPageShell contentClassName="space-y-5">
      <AsyncFeedback
        loading={loading}
        loadingMessage="섬기는 공동체 정보를 불러오는 중..."
        error={error ?? ""}
        onRetry={() => void loadServiceGroupContent()}
      />

      {!loading && !error && (
        <>
          {content.groups.length > 0 ? (
            <div className="grid grid-cols-1 gap-5 md:grid-cols-2 xl:grid-cols-3">
              {content.groups.map((group, index) => {
                const DeptIcon =
                  (group.deptCode
                    ? DEPARTMENT_ICON_BY_DEPT_CODE[group.deptCode]
                    : undefined) ??
                  HandHeart;
                const leaderName = getGroupLeader(group);

                return (
                  <article
                    key={group.deptCode || `${group.title}-${index}`}
                    className="group flex flex-col overflow-hidden border border-slate-200 bg-white transition-colors hover:border-brand-primary/40 hover:shadow-panel"
                  >
                    <div className="flex items-center gap-3 border-b border-slate-200 px-4 py-4">
                      <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-full bg-brand-primary/10 text-brand-primary">
                        <DeptIcon
                          aria-hidden="true"
                          className="h-9 w-9"
                          strokeWidth={1.4}
                        />
                      </span>
                      <div className="min-w-0 flex-1">
                        <h3 className="text-lg font-bold text-brand-dark">
                          {group.title}
                        </h3>
                        <p className="mt-1 line-clamp-2 text-sm text-slate-500">
                          {group.description}
                        </p>
                        {leaderName && (
                          <p className="mt-2 text-xs text-slate-600">
                            부서장 {leaderName}
                            {group.leaderRole && ` · ${group.leaderRole}`}
                          </p>
                        )}
                      </div>
                    </div>

                    <div className="aspect-[16/9] overflow-hidden bg-slate-100">
                      {renderPhoto(
                        resolveServiceGroupImageUrl(group),
                        DeptIcon,
                        `${group.title} 대표 이미지`,
                      )}
                    </div>

                    <div className="p-3">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        className="w-full justify-center border-brand-primary/40 text-brand-primary hover:bg-brand-primary/5"
                        onClick={() => setSelectedGroupIndex(index)}
                      >
                        상세보기
                        <ChevronRight aria-hidden="true" className="h-4 w-4" />
                      </Button>
                    </div>
                  </article>
                );
              })}
            </div>
          ) : (
            <p className="rounded-md border border-dashed border-slate-300 px-4 py-8 text-center text-sm text-slate-500">
              등록된 봉사 부서 정보가 없습니다.
            </p>
          )}
        </>
      )}

      <Dialog
        open={isDetailOpen}
        onOpenChange={(open) => {
          if (!open) setSelectedGroupIndex(null);
        }}
      >
        {selectedGroup && (
          <ServiceGroupPageWrite
            group={selectedGroup}
            showGalleryPreview={selectedGroupIndex === 0}
            departmentIcon={DEPARTMENT_ICON_BY_DEPT_CODE[selectedGroup.deptCode ?? ""] ?? HandHeart}
            leaderName={getGroupLeader(selectedGroup)}
          />
        )}
      </Dialog>
    </DetailPageShell>
  );
}

