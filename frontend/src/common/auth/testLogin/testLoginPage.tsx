import { AlertCircle, Building2, ChevronLeft, ChevronRight, Search, Users } from "lucide-react";
import { useTestLogin } from "./testLoginHook";
import type { TestUser } from "./testLoginModel";

const inputClass = "w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none focus:border-brand-primary focus:ring-2 focus:ring-brand-primary/20";
const secondaryButtonClass = "rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 focus-visible:outline focus-visible:outline-2 focus-visible:outline-brand-primary disabled:cursor-not-allowed disabled:opacity-40";
const accountLabels: Record<TestUser["accountState"], string> = {
  active: "사용 가능",
  inactive: "비활성",
  locked: "잠금",
  deleted: "삭제",
};

function Pagination({ page, totalCount, pageSize, busy, onChange }: {
  page: number;
  totalCount: number;
  pageSize: number;
  busy: boolean;
  onChange: (page: number) => void;
}) {
  const totalPages = Math.ceil(totalCount / pageSize);
  const start = Math.max(0, Math.min(page - 2, totalPages - 5));
  const pages = Array.from({ length: Math.min(totalPages, 5) }, (_, index) => start + index);
  return (
    <nav aria-label="목록 페이지" className="flex flex-wrap items-center justify-center gap-2 border-t border-slate-200 px-4 py-4">
      <span className="w-full text-center text-sm text-slate-500">총 {totalCount.toLocaleString()}건</span>
      <button type="button" className={secondaryButtonClass} disabled={busy || page === 0} onClick={() => onChange(page - 1)}>
        <span className="flex items-center gap-1"><ChevronLeft size={16} aria-hidden="true" /> 이전</span>
      </button>
      {pages.map((number) => (
        <button key={number} type="button" aria-label={`${number + 1}페이지`} aria-current={page === number ? "page" : undefined}
          disabled={busy} onClick={() => onChange(number)}
          className={`min-w-9 rounded-md px-2 py-2 text-sm font-semibold focus-visible:outline focus-visible:outline-2 focus-visible:outline-brand-primary disabled:opacity-40 ${page === number ? "bg-brand-primary text-white" : "text-slate-700 hover:bg-slate-100"}`}>
          {number + 1}
        </button>
      ))}
      <button type="button" className={secondaryButtonClass} disabled={busy || page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        <span className="flex items-center gap-1">다음 <ChevronRight size={16} aria-hidden="true" /></span>
      </button>
    </nav>
  );
}

export default function TestLoginPage() {
  const state = useTestLogin();
  const result = state.corp ? state.users : state.corps;
  return (
    <main className="min-h-screen bg-slate-50 px-4 py-8 sm:px-6 sm:py-12">
      <div className="mx-auto max-w-5xl space-y-6">
        <header className="space-y-2">
          <p className="text-sm font-semibold text-brand-primary">LOCAL DEVELOPMENT</p>
          <h1 className="text-2xl font-bold text-brand-dark sm:text-3xl">로컬 테스트 접속</h1>
          <p className="text-sm leading-6 text-slate-600">기관과 사용자를 선택해 해당 계정의 화면과 권한을 확인합니다.</p>
        </header>

        <div className="flex gap-3 rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm leading-6 text-amber-900">
          <AlertCircle size={20} className="mt-0.5 shrink-0" aria-hidden="true" />
          <p>선택한 계정으로 데이터를 변경할 수 있습니다. 메뉴·버튼 확인용이며 서버 API 전체 인가 검증은 아닙니다.</p>
        </div>
        {state.error && <p role="alert" className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-700">{state.error}</p>}

        <section className="overflow-hidden rounded-lg border border-slate-200 bg-white shadow-panel">
          <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-200 p-5 sm:p-6">
            <div className="flex items-start gap-3">
              <span className="rounded-lg bg-slate-100 p-2 text-brand-primary">
                {state.corp ? <Users size={20} aria-hidden="true" /> : <Building2 size={20} aria-hidden="true" />}
              </span>
              <div>
                <p className="text-xs font-semibold text-brand-primary">{state.corp ? "02 사용자 선택" : "01 기관·사업장 선택"}</p>
                <h2 className="mt-1 text-lg font-bold text-brand-dark">{state.corp ? state.corp.corpName : "접속할 기관을 선택해 주세요"}</h2>
                <p className="mt-1 text-sm text-slate-500">{state.corp ? state.corp.domainName || "도메인 미지정" : "기관명 또는 도메인으로 검색할 수 있습니다."}</p>
              </div>
            </div>
            {state.corp && <button type="button" className={secondaryButtonClass} disabled={state.busy} onClick={() => state.setCorp(null)}>사업장 변경</button>}
          </div>

          <form className="grid gap-3 bg-slate-50 p-5 sm:grid-cols-[1fr_1fr_auto] sm:items-end sm:p-6" onSubmit={(event) => {
            event.preventDefault();
            void (state.corp ? state.findUsers(0, true) : state.findCorps(0, true));
          }}>
            <label className="space-y-1.5 text-sm font-medium text-slate-700">
              <span>{state.corp ? "이름" : "기관명"}</span>
              <input className={inputClass} value={state.corp ? state.name : state.corpName}
                onChange={(event) => state.corp ? state.setName(event.target.value) : state.setCorpName(event.target.value)} />
            </label>
            <label className="space-y-1.5 text-sm font-medium text-slate-700">
              <span>{state.corp ? "부서" : "도메인"}</span>
              <input className={inputClass} value={state.corp ? state.department : state.domain}
                onChange={(event) => state.corp ? state.setDepartment(event.target.value) : state.setDomain(event.target.value)} />
            </label>
            <button disabled={state.busy} className="flex items-center justify-center gap-2 rounded-md bg-brand-primary px-5 py-2 text-sm font-semibold text-white hover:bg-brand-primary/90 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-primary disabled:opacity-40" type="submit">
              <Search size={16} aria-hidden="true" /> 검색
            </button>
          </form>

          <div className="overflow-x-auto">
            <table className="w-full min-w-[560px] text-left text-sm">
              <thead className="border-y border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                <tr>{(state.corp ? ["이름", "아이디", "부서", "상태", ""] : ["기관명", "도메인", "기관 / 사업장", ""]).map((label, index) => <th key={index} scope="col" className="px-5 py-3">{label}</th>)}</tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {!state.corp && state.corps?.items.map((item) => (
                  <tr key={`${item.tenantId}-${item.branchId}`} className="hover:bg-slate-50">
                    <td className="px-5 py-4 font-medium text-slate-900">{item.corpName}</td>
                    <td className="px-5 py-4 text-slate-600">{item.domainName || "도메인 미지정"}</td>
                    <td className="px-5 py-4 text-slate-500">{item.tenantId} / {item.branchId}</td>
                    <td className="px-5 py-4 text-right"><button type="button" className={secondaryButtonClass} disabled={state.busy} onClick={() => void state.selectCorp(item)} aria-label={`${item.corpName} 선택`}>선택</button></td>
                  </tr>
                ))}
                {state.corp && state.users?.items.map((item) => (
                  <tr key={item.userId} className="hover:bg-slate-50">
                    <td className="px-5 py-4 font-medium text-slate-900">{item.userName}</td>
                    <td className="px-5 py-4 text-slate-600">{item.userId}</td>
                    <td className="px-5 py-4 text-slate-600">{item.department || "부서 미지정"}</td>
                    <td className="px-5 py-4"><span className={`rounded-full px-2.5 py-1 text-xs font-medium ${item.selectable ? "bg-emerald-50 text-emerald-700" : "bg-slate-100 text-slate-600"}`}>{accountLabels[item.accountState]}</span></td>
                    <td className="px-5 py-4 text-right"><button type="button" className={secondaryButtonClass} disabled={state.busy || !item.selectable} onClick={() => void state.login(item)} aria-label={`${item.userName} (${item.userId}) 접속`}>접속</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {result?.items.length === 0 && <p className="px-5 py-10 text-center text-sm text-slate-500">검색 결과가 없습니다.</p>}
          {state.busy && <p role="status" className="px-5 py-3 text-center text-sm text-slate-500">처리 중입니다...</p>}
          {result && <Pagination
            page={state.corp ? state.userPage : state.corpPage}
            totalCount={result.totalCount}
            pageSize={result.pageSize}
            busy={state.busy}
            onChange={(page) => void (state.corp ? state.findUsers(page) : state.findCorps(page))}
          />}
          {state.corp && <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4">
            <p className="text-sm text-slate-500">비활성·잠금·삭제 계정은 접속할 수 없습니다.</p>
            <button type="button" className={secondaryButtonClass} disabled={state.busy} onClick={state.skip}>로그인 건너뛰기</button>
          </div>}
        </section>
      </div>
    </main>
  );
}
