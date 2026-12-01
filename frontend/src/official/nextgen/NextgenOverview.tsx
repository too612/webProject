import { Calendar, Users } from "lucide-react";
import NextgenDepartmentIntro from "./NextgenDepartmentIntro";

type Props = {
  page: "school" | "youth";
  introductionTitle: string;
  worshipCards: { label: string; value: string }[];
};

export default function NextgenOverview({ page, introductionTitle, worshipCards }: Readonly<Props>) {
  return (
    <section aria-label="예배 및 공동체 정보" className="grid gap-5 px-6 py-6 md:px-8 md:py-8 lg:grid-cols-2">
      <div className="min-w-0 rounded-lg border border-slate-200 bg-white p-5">
        <h3 className="flex items-center gap-2 text-lg font-bold text-brand-dark">
          <Calendar aria-hidden="true" className="h-5 w-5 text-brand-primary" />
          예배 안내
        </h3>
        <dl className="mt-4 divide-y divide-slate-200">
          {worshipCards.map((card) => (
            <div key={card.label} className="grid grid-cols-[5rem_minmax(0,1fr)] gap-3 py-3 text-sm">
              <dt className="font-bold text-brand-primary">{card.label}</dt>
              <dd className="whitespace-pre-line leading-6 text-slate-700">{card.value}</dd>
            </div>
          ))}
        </dl>
        <p className="mt-3 text-xs leading-5 text-slate-600">
          기존 안내입니다. 최신 예배 시간과 장소는 교회에 확인해 주세요.
        </p>
      </div>
      <div className="min-w-0 rounded-lg border border-slate-200 bg-white p-5">
        <h3 className="mb-4 flex items-center gap-2 text-lg font-bold text-brand-dark">
          <Users aria-hidden="true" className="h-5 w-5 text-brand-primary" />
          {introductionTitle}
        </h3>
        <NextgenDepartmentIntro page={page} />
      </div>
    </section>
  );
}
