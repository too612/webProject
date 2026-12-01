import { useCallback, useEffect, useRef, useState } from "react";
import { AsyncFeedback } from "../../common/ui";
import { getNextgenDepartment, type NextgenDepartment } from "./nextgenDepartmentApi";

export default function NextgenDepartmentIntro({ page }: Readonly<{ page: "school" | "youth" }>) {
  const [department, setDepartment] = useState<NextgenDepartment | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const requestId = useRef(0);

  const load = useCallback(async () => {
    const id = ++requestId.current;
    setLoading(true);
    setError("");
    try {
      const result = await getNextgenDepartment(page);
      if (id === requestId.current) setDepartment(result);
    } catch (e) {
      if (id === requestId.current) {
        setError(e instanceof Error && e.message.trim() ? e.message : "부서 정보 조회에 실패했습니다.");
      }
    } finally {
      if (id === requestId.current) setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
    return () => { requestId.current++; };
  }, [load]);

  return (
    <div className="min-w-0">
      <AsyncFeedback loading={loading} loadingMessage="부서 정보를 불러오는 중..." error={error} onRetry={() => void load()} />
      {!loading && !error && (department ? (
        <div>
          <dl className="overflow-hidden rounded-md border border-slate-200">
            {[
              { label: "부서", value: department.departmentName },
              { label: "담당교역자", value: department.leaderName?.trim() || "미등록" },
              { label: "학생", value: `${department.studentCount}명` },
            ].map((row) => (
              <div key={row.label} className="grid grid-cols-[6rem_minmax(0,1fr)] border-b border-slate-200 last:border-b-0">
                <dt className="flex items-center justify-center bg-brand-primary px-3 py-3 text-sm font-bold text-white">
                  {row.label}
                </dt>
                <dd className="bg-brand-primary/5 px-4 py-3 text-sm leading-6 text-slate-700">
                  {row.value}
                </dd>
              </div>
            ))}
          </dl>
          <p className="mt-3 text-xs leading-5 text-slate-600">
            학생 수는 부서장을 제외한 해당 부서 직접 소속 미삭제 인력 수입니다. 학생 여부와 재직 상태는 구분하지 않습니다.
          </p>
        </div>
      ) : <p className="text-sm text-slate-600">등록된 부서 정보가 없습니다.</p>)}
    </div>
  );
}
