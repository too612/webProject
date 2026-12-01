import { CircleCheck, HeartHandshake, UserRound, X, type LucideIcon } from "lucide-react";
import * as DialogPrimitive from "@radix-ui/react-dialog";
import { DialogDescription, DialogTitle, ImageGallery, NavigationDialogContent } from "@/common/ui";
import {
  SERVICE_GROUP_GALLERY_PREVIEW_IMAGES,
  resolveServiceGroupImageUrl,
  toServiceGroupGuide,
  type ServiceGroup,
} from "./serviceGroupModel";

type ServiceGroupPageWriteProps = {
  group: ServiceGroup;
  showGalleryPreview: boolean;
  departmentIcon: LucideIcon;
  leaderName: string | undefined;
};

export default function ServiceGroupPageWrite({
  group,
  showGalleryPreview,
  departmentIcon: DeptIcon,
  leaderName,
}: Readonly<ServiceGroupPageWriteProps>) {
  const guide = toServiceGroupGuide(group);
  const imageUrl = resolveServiceGroupImageUrl(group);

  return (
    <NavigationDialogContent className="w-fit max-w-5xl">
      <div className="flex shrink-0 items-center justify-between gap-3 border-b border-slate-100 px-5 py-4 md:px-7">
        <div className="min-w-0">
          <p className="text-xs font-semibold tracking-widest text-brand-primary">
            함께하는 섬김
          </p>
          <DialogTitle className="mt-1 break-words text-xl font-bold text-brand-dark md:text-2xl">
            {group.title}
          </DialogTitle>
        </div>
        <DialogPrimitive.Close
          aria-label="상세보기 닫기"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border border-slate-200 text-slate-500 transition-colors hover:bg-slate-50 hover:text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary"
        >
          <X aria-hidden="true" className="h-5 w-5" />
        </DialogPrimitive.Close>
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-5 md:p-7">
        <ImageGallery
          label={group.title}
          images={[
            ...(imageUrl ? [imageUrl] : []),
            ...(group.imageUrls ?? []),
            ...(showGalleryPreview ? SERVICE_GROUP_GALLERY_PREVIEW_IMAGES : []),
          ]}
        >
          <div className="space-y-6">
            <div className="bg-gradient-to-br from-brand-primary/10 via-slate-50 to-white px-5 py-6 md:px-7 md:py-7">
              <div className="flex items-start gap-4">
                <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-white text-brand-primary shadow-sm">
                  <DeptIcon aria-hidden="true" className="h-8 w-8" strokeWidth={1.5} />
                </span>
                <div className="min-w-0">
                  <h3 className="text-lg font-bold leading-relaxed text-brand-dark">
                    {guide.tagline}
                  </h3>
                  <DialogDescription className="mt-2 text-sm leading-7 text-slate-600">
                    {guide.introduction}
                  </DialogDescription>
                </div>
              </div>
            </div>

            <div className="grid grid-cols-[repeat(auto-fit,minmax(min(100%,17rem),1fr))] gap-6 md:gap-7">
              <div className="min-w-0 space-y-5">
                <section className="rounded-xl border border-slate-200 p-4">
                  <h3 className="flex items-center gap-2 text-sm font-bold text-brand-dark">
                    <UserRound aria-hidden="true" className="h-4 w-4 text-brand-primary" />
                    부서장 안내
                  </h3>
                  {leaderName ? (
                    <>
                      <p className="mt-3 break-words text-lg font-bold text-brand-dark">
                        {leaderName}
                        {group.leaderRole && (
                          <span className="ml-2 text-sm font-medium text-slate-500">
                            {group.leaderRole}
                          </span>
                        )}
                      </p>
                      <p className="mt-2 text-sm leading-6 text-slate-600">
                        {group.title}의 사역과 참여 방법은 부서장에게 문의해 주세요.
                        함께할 수 있는 역할을 상의하며 첫걸음을 준비해 보세요.
                      </p>
                    </>
                  ) : (
                    <p className="mt-3 text-sm leading-6 text-slate-600">
                      부서장 정보와 참여 문의는 교회 사무실을 통해 안내받으실 수 있습니다.
                    </p>
                  )}
                </section>

                {group.members.length > 0 && (
                  <section>
                    <h3 className="text-sm font-bold text-brand-dark">함께 섬기는 구성원</h3>
                    <ul className="mt-2 divide-y divide-slate-100">
                      {group.members.map((member, index) => (
                        <li key={`${member.name}-${member.role}-${index}`} className="py-2.5">
                          <p className="text-sm font-medium text-slate-800">
                            {member.name}
                            <span className="ml-2 font-normal text-slate-500">{member.role}</span>
                          </p>
                          {member.summary && (
                            <p className="mt-1 text-sm text-slate-600">{member.summary}</p>
                          )}
                        </li>
                      ))}
                    </ul>
                  </section>
                )}
              </div>
              <div className="min-w-0 space-y-6">
                <section>
                  <h3 className="text-base font-bold text-brand-dark">이런 섬김을 함께해요</h3>
                  <ul className="mt-3 space-y-3">
                    {guide.activities.map((activity) => (
                      <li key={activity} className="flex items-start gap-3 rounded-xl border border-slate-100 bg-slate-50 px-4 py-3 text-sm leading-6 text-slate-700">
                        <CircleCheck aria-hidden="true" className="mt-1 h-4 w-4 shrink-0 text-brand-primary" />
                        {activity}
                      </li>
                    ))}
                  </ul>
                </section>

                <section>
                  <h3 className="flex items-center gap-2 text-base font-bold text-brand-dark">
                    <HeartHandshake aria-hidden="true" className="h-5 w-5 text-brand-primary" />
                    이런 마음이라면 함께해요
                  </h3>
                  <ul className="mt-3 space-y-2">
                    {guide.participation.map((item) => (
                      <li key={item} className="flex items-start gap-2 text-sm leading-6 text-slate-600">
                        <span aria-hidden="true" className="mt-2.5 h-1 w-1 shrink-0 rounded-full bg-brand-primary" />
                        {item}
                      </li>
                    ))}
                  </ul>
                </section>

                <section className="rounded-xl bg-brand-primary/5 p-4">
                  <h3 className="text-sm font-bold text-brand-dark">참여는 이렇게 시작해 보세요</h3>
                  <ol className="mt-3 space-y-2 text-sm leading-6 text-slate-700">
                    <li>1. 관심 있는 역할과 나눌 수 있는 시간·재능을 생각해 보세요.</li>
                    <li>2. 부서장 또는 교회 사무실에 참여 방법을 문의해 주세요.</li>
                    <li>3. 담당자와 역할 및 준비 사항을 확인하고 함께 시작해요.</li>
                  </ol>
                </section>
              </div>
            </div>
          </div>
        </ImageGallery>
      </div>
    </NavigationDialogContent>
  );
}
