import { ArrowDown, ArrowRight } from "lucide-react";
import {
  DetailPageShell,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "../../../common/ui";
import { COURSE_PATHWAYS } from "./courseModel";

const STAGE_COLORS = [
  {
    border: "border-t-red-500",
    text: "text-red-700",
    background: "bg-red-50",
    glow: "bg-red-100",
  },
  {
    border: "border-t-orange-500",
    text: "text-orange-700",
    background: "bg-orange-50",
    glow: "bg-orange-100",
  },
  {
    border: "border-t-green-500",
    text: "text-green-700",
    background: "bg-green-50",
    glow: "bg-green-100",
  },
  {
    border: "border-t-sky-500",
    text: "text-sky-700",
    background: "bg-sky-50",
    glow: "bg-sky-100",
  },
  {
    border: "border-t-purple-500",
    text: "text-purple-700",
    background: "bg-purple-50",
    glow: "bg-purple-100",
  },
];

export default function CoursePage() {
  return (
    <DetailPageShell contentClassName="space-y-6">
      <div className="space-y-8">
        <section className="mx-auto max-w-3xl space-y-3 py-3 text-center">
          <h2 className="text-xl font-extrabold text-brand-dark md:text-2xl">
            두날개 양육 프로세스
          </h2>
          <div
            className="mx-auto h-1 w-[30%] bg-brand-primary"
            aria-hidden="true"
          />
          <p className="text-sm leading-relaxed text-slate-600 md:text-base">
            성인부터 어린이까지 복음을 만나 공동체에 함께하며, 말씀 안에서
            성장하고 이웃을 섬기는 과정을 소개합니다.
          </p>
        </section>

        <Tabs defaultValue="adult">
          <TabsList
            aria-label="세대별 양육과정"
            className="flex h-auto w-full justify-start rounded-none border-b border-slate-200 bg-transparent p-0"
          >
            {COURSE_PATHWAYS.map((pathway) => (
              <TabsTrigger
                key={pathway.id}
                value={pathway.id}
                className="flex-1 rounded-none border-b-2 border-transparent px-3 py-3 font-semibold text-slate-500 shadow-none data-[state=active]:border-brand-primary data-[state=active]:bg-transparent data-[state=active]:text-brand-primary data-[state=active]:shadow-none"
              >
                {pathway.label}
              </TabsTrigger>
            ))}
          </TabsList>

          {COURSE_PATHWAYS.map((pathway) => (
            <TabsContent
              key={pathway.id}
              value={pathway.id}
              className="mt-6 space-y-8"
            >
              <section
                aria-labelledby={`${pathway.id}-title`}
                className="space-y-5"
              >
                <div
                  className={`mx-auto grid max-w-2xl items-end justify-center gap-3 ${pathway.images.length > 1 ? "grid-cols-3" : "grid-cols-1"}`}
                >
                  {pathway.images.map((image) => (
                    <figure key={image.src} className="min-w-0 text-center">
                      <img
                        src={image.src}
                        alt={`${image.label} 두날개 프로세스`}
                        className="mx-auto aspect-square w-full max-w-48 object-contain"
                      />
                      {pathway.images.length > 1 && (
                        <figcaption className="mt-2 text-sm font-semibold text-slate-600">
                          {image.label}
                        </figcaption>
                      )}
                    </figure>
                  ))}
                </div>
                <div className="space-y-2 text-center">
                  <h3
                    id={`${pathway.id}-title`}
                    className="text-lg font-extrabold text-brand-dark md:text-xl"
                  >
                    {pathway.title}
                  </h3>
                  <p className="text-sm leading-relaxed text-slate-600">
                    {pathway.description}
                  </p>
                </div>
              </section>

              <section aria-labelledby={`${pathway.id}-stages`}>
                <h4
                  id={`${pathway.id}-stages`}
                  className="mb-3 text-lg font-bold text-brand-dark"
                >
                  단계별 과정
                </h4>
                <ol
                  className={`grid gap-5 sm:grid-cols-2 lg:grid-cols-3 ${pathway.stages.length === 4 ? "xl:grid-cols-4" : "xl:grid-cols-5"}`}
                >
                  {pathway.stages.map((stage, index) => (
                    <li key={stage.stage} className="relative min-w-0">
                      <div
                        className={`relative h-full overflow-hidden rounded-xl border border-slate-200 border-t-4 bg-white p-5 shadow-sm ${STAGE_COLORS[index].border}`}
                      >
                        <div
                          aria-hidden="true"
                          className={`pointer-events-none absolute -right-7 -top-8 h-24 w-24 rounded-full opacity-70 blur-2xl ${STAGE_COLORS[index].glow}`}
                        />
                        <div className="relative">
                          <span
                            className={`flex h-9 w-9 items-center justify-center rounded-full text-sm font-bold ${STAGE_COLORS[index].background} ${STAGE_COLORS[index].text}`}
                          >
                            {String(index + 1).padStart(2, "0")}
                          </span>
                          <p
                            className={`mt-4 text-xs font-bold ${STAGE_COLORS[index].text}`}
                          >
                            {stage.stage}
                          </p>
                          <h5 className="mt-2 break-keep text-base font-bold text-brand-dark">
                            {stage.title}
                          </h5>
                          <p className="mt-1 break-words text-xs text-slate-500">
                            {stage.name}
                          </p>
                          <p className="mt-3 break-keep text-sm leading-6 text-slate-600">
                            {stage.description}
                          </p>
                        </div>
                      </div>
                      {index < pathway.stages.length - 1 && (
                        <>
                          <ArrowDown
                            aria-hidden="true"
                            className="absolute -bottom-[18px] left-1/2 z-10 h-4 w-4 -translate-x-1/2 text-slate-400 sm:hidden"
                          />
                          <ArrowRight
                            aria-hidden="true"
                            className="absolute -right-[18px] top-1/2 z-10 hidden h-4 w-4 -translate-y-1/2 text-slate-400 xl:block"
                          />
                        </>
                      )}
                    </li>
                  ))}
                </ol>
              </section>
            </TabsContent>
          ))}
        </Tabs>
      </div>
    </DetailPageShell>
  );
}
