import { CalendarDays, HeartHandshake, MessageCircle, UserRound, Users, X } from "lucide-react";
import * as DialogPrimitive from "@radix-ui/react-dialog";
import { DialogDescription, DialogTitle, ImageGallery, NavigationDialogContent } from "@/common/ui";
import {
  CELL_GROUP_GALLERY_PREVIEW_IMAGES,
  getCellGroupCategory,
  getCellGroupTitle,
  resolveCellGroupImageUrl,
  type CellGroup,
} from "./cellGroupModel";

type CellGroupPageWriteProps = {
  group: CellGroup;
  showGalleryPreview: boolean;
};

export default function CellGroupPageWrite({ group, showGalleryPreview }: Readonly<CellGroupPageWriteProps>) {
  const leader = group.members.find((member) => /(셀리더|리더|셀장|인도)/.test(member.role));
  const imageUrl = resolveCellGroupImageUrl(group);

  return (
    <NavigationDialogContent className="w-fit max-w-5xl">
      <div className="flex shrink-0 items-center justify-between gap-3 border-b border-slate-100 px-5 py-4 md:px-6">
        <div className="min-w-0">
          <p className="mb-1 text-xs font-semibold tracking-wide text-brand-primary">{getCellGroupCategory(group)}</p>
          <DialogTitle className="break-words text-xl font-bold text-brand-dark">
            {getCellGroupTitle(group)}
          </DialogTitle>
        </div>
        <DialogPrimitive.Close
          aria-label="상세보기 닫기"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border border-slate-200 text-slate-500 transition-colors hover:bg-slate-50 hover:text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary"
        >
          <X aria-hidden="true" className="h-5 w-5" />
        </DialogPrimitive.Close>
      </div>
      <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-5 md:p-7">
        <ImageGallery
          label={getCellGroupTitle(group)}
          images={[
            ...(imageUrl ? [imageUrl] : []),
            ...(group.imageUrls ?? []),
            ...(showGalleryPreview ? CELL_GROUP_GALLERY_PREVIEW_IMAGES : []),
          ]}
        >
          <div className="grid grid-cols-[repeat(auto-fit,minmax(min(100%,17rem),1fr))] gap-6">
            <div className="min-w-0 space-y-6">
              <section className="rounded-2xl bg-gradient-to-br from-brand-primary/10 to-slate-50 p-5">
                <h3 className="flex items-center gap-2 text-base font-bold text-brand-dark">
                  <HeartHandshake aria-hidden="true" className="h-5 w-5 shrink-0 text-brand-primary" />
                  우리 셀을 소개합니다
                </h3>
                <DialogDescription className="mt-3 whitespace-pre-line text-sm leading-7 text-slate-600">
                  {group.description}
                </DialogDescription>
              </section>
              <section>
                <h3 className="flex items-center gap-2 text-base font-bold text-brand-dark">
                  <Users aria-hidden="true" className="h-5 w-5 text-brand-primary" />
                  함께하는 구성원
                  <span className="ml-auto text-xs font-medium text-slate-500">{group.members.length}명</span>
                </h3>
                {group.members.length > 0 ? (
                  <ul className="mt-3 grid gap-2 sm:grid-cols-2">
                    {group.members.map((member, index) => (
                      <li key={`${member.name}-${member.role}-${index}`} className="min-w-0 rounded-xl border border-slate-100 bg-slate-50 px-4 py-3">
                        <p className="break-words text-sm font-medium text-slate-800">{member.name}</p>
                        <p className="mt-1 text-xs text-slate-500">{member.role}</p>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 rounded-xl border border-dashed border-slate-200 p-4 text-sm text-slate-500">
                    등록된 구성원 정보가 없습니다.
                  </p>
                )}
              </section>
            </div>
            <div className="min-w-0 space-y-4">
              <section className="rounded-2xl border border-slate-200 p-5">
                <h3 className="flex items-center gap-2 text-sm font-bold text-brand-dark">
                  <UserRound aria-hidden="true" className="h-4 w-4 text-brand-primary" />
                  담당자 안내
                </h3>
                <dl className="mt-4 space-y-4 text-sm text-slate-700">
                  <div>
                    <dt className="text-xs text-slate-500">셀리더</dt>
                    <dd className="mt-1 break-words font-semibold">{leader?.name ?? "등록된 셀리더 정보가 없습니다."}</dd>
                  </div>
                  {group.pastorName && (
                    <div>
                      <dt className="text-xs text-slate-500">담당 목회자</dt>
                      <dd className="mt-1 break-words font-semibold">{group.pastorName}</dd>
                    </div>
                  )}
                  {group.elderName && (
                    <div>
                      <dt className="text-xs text-slate-500">담당 장로</dt>
                      <dd className="mt-1 break-words font-semibold">{group.elderName}</dd>
                    </div>
                  )}
                </dl>
              </section>
              {group.meetingInfo && (
                <section className="rounded-2xl border border-slate-200 p-5">
                  <h3 className="flex items-center gap-2 text-sm font-bold text-brand-dark">
                    <CalendarDays aria-hidden="true" className="h-4 w-4 text-brand-primary" />
                    모임 안내
                  </h3>
                  <p className="mt-3 whitespace-pre-line text-sm leading-6 text-slate-600">{group.meetingInfo}</p>
                </section>
              )}
              <div className="rounded-2xl bg-brand-primary/5 p-5">
                <p className="flex items-center gap-2 text-sm font-bold text-brand-dark">
                  <MessageCircle aria-hidden="true" className="h-4 w-4 text-brand-primary" />
                  함께하고 싶으신가요?
                </p>
                <p className="mt-2 text-sm leading-6 text-slate-600">
                  모임 참여 방법은 셀리더 또는 교회 사무실에 문의해 주세요.
                </p>
              </div>
            </div>
          </div>
        </ImageGallery>
      </div>
    </NavigationDialogContent>
  );
}
