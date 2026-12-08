import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { authApi } from "../authApi";
import { useAuthStore } from "../authStore";
import type { TermsType } from "../register/registerModel";
import { termsApi, type TermsStatus } from "./termsApi";

export default function TermsReconsentPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? "/";
  const authenticated = useAuthStore((state) => state.isAuthenticated);
  const clearAuth = useAuthStore((state) => state.clearAuth);
  const [status, setStatus] = useState<TermsStatus | null>(null);
  const [checked, setChecked] = useState<Partial<Record<TermsType, boolean>>>({});
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const savingRef = useRef(false);
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    if (!authenticated) {
      navigate("/auth/login", { replace: true, state: { from } });
      return;
    }
    let active = true;
    setLoading(true);
    setError("");
    termsApi.status().then((result) => {
      if (!active) return;
      if (!result.requiresReconsent) {
        navigate(from, { replace: true });
        return;
      }
      if (!result.policies.TERMS || !result.policies.PRIVACY) {
        throw new Error("현재 유효한 필수 약관을 확인할 수 없습니다.");
      }
      setChecked({});
      setStatus(result);
    }).catch((failure: unknown) => {
      if (active) setError(failure instanceof Error ? failure.message : "약관을 불러오지 못했습니다.");
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [authenticated, from, navigate, retry]);

  const submit = useCallback(async () => {
    if (savingRef.current) return;
    if (!status || !checked.TERMS || !checked.PRIVACY) {
      setError("필수 약관에 동의해 주세요.");
      return;
    }
    const items = (["TERMS", "PRIVACY", "MARKETING"] as const)
      .filter((type) => checked[type] && status.policies[type])
      .map((type) => ({ termsType: type, termsVersion: status.policies[type]!.termsVersion, isAgreed: true }));
    savingRef.current = true;
    setSaving(true);
    setError("");
    try {
      await termsApi.consent(items);
      navigate(from, { replace: true });
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : "약관 동의를 저장하지 못했습니다.");
    } finally {
      savingRef.current = false;
      setSaving(false);
    }
  }, [checked, from, navigate, status]);

  const logout = async () => {
    setSaving(true);
    if (await authApi.logout()) {
      clearAuth();
      navigate("/auth/login", { replace: true });
    } else {
      setError("로그아웃하지 못했습니다. 다시 시도해 주세요.");
      setSaving(false);
    }
  };

  return (
    <section className="w-full max-w-2xl space-y-5 border border-slate-200 bg-white p-6 shadow-panel">
      <h2 className="text-xl font-bold text-brand-dark">변경된 약관 동의</h2>
      <p className="text-sm text-slate-600">서비스를 계속 이용하려면 필수 약관에 동의해 주세요. 동의하지 않으면 로그아웃할 수 있습니다.</p>
      {loading && <p role="status">약관을 불러오는 중입니다.</p>}
      {error && <div role="alert" className="text-sm text-red-600">{error}
        <button type="button" className="ml-3 underline" onClick={() => setRetry((value) => value + 1)}>다시 확인</button>
      </div>}
      {!loading && status && (["TERMS", "PRIVACY", "MARKETING"] as const).map((type) => {
        const policy = status.policies[type];
        if (!policy) return null;
        return <div key={type} className="space-y-2 rounded border border-slate-200 p-4">
          <label className="flex items-center gap-2 text-sm font-medium">
            <input type="checkbox" checked={!!checked[type]} disabled={saving}
              onChange={(event) => setChecked((previous) => ({ ...previous, [type]: event.target.checked }))} />
            {policy.title} ({type === "MARKETING" ? "선택" : "필수"})
          </label>
          <p className="text-xs text-slate-500">버전: {policy.termsVersion}</p>
          <div className="max-h-48 overflow-y-auto whitespace-pre-line rounded bg-slate-50 p-3 text-xs leading-relaxed">{policy.content}</div>
          {type === "MARKETING" && <p className="text-xs text-slate-500">선택하지 않아도 기존 수신 설정은 변경되지 않습니다.</p>}
        </div>;
      })}
      <button type="button" onClick={submit} disabled={loading || saving || !status || !checked.TERMS || !checked.PRIVACY}
        className="w-full rounded bg-brand-primary py-2.5 text-white disabled:opacity-40">동의하고 계속</button>
      <button type="button" onClick={logout} disabled={saving} className="w-full rounded border py-2.5">동의하지 않고 로그아웃</button>
    </section>
  );
}
