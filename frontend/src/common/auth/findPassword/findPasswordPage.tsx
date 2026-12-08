import { Alert, AlertDescription, Input } from "../../ui";
import { useFindPassword } from "./findPasswordHook";
import { PasswordChecklist, PasswordInput } from "../password/PasswordInput";

export default function FindPasswordPage() {
  const {
    step,
    userId,
    email,
    code,
    newPassword,
    confirmPassword,
    expiresInMinutes,
    message,
    messageType,
    isSubmitting,
    setUserId,
    setEmail,
    setCode,
    setNewPassword,
    setConfirmPassword,
    setStep,
    onSubmitUserInfo,
    onSubmitCode,
    onSubmitReset,
  } = useFindPassword();

  return (
    <section className="w-full max-w-md">
      <div className="rounded-none border border-slate-200 bg-white shadow-panel p-6 md:p-7 space-y-6">
        <div className="space-y-2 pb-4 border-b border-slate-200">
          <h2 className="text-xl md:text-2xl font-bold text-brand-dark">
            비밀번호 찾기
          </h2>
          <p className="text-sm text-gray-600 leading-relaxed">
            본인 인증 후 새로운 비밀번호를 설정해 주세요.
          </p>
        </div>

        {message && (
          <Alert
            variant={messageType === "success" ? "success" : "destructive"}
          >
            <AlertDescription>{message}</AlertDescription>
          </Alert>
        )}

        {step === 1 && (
          <form className="space-y-4" onSubmit={onSubmitUserInfo}>
            <div className="space-y-1.5">
              <label
                htmlFor="userId"
                className="block text-sm font-medium text-gray-700"
              >
                아이디
              </label>
              <Input
                id="userId"
                value={userId}
                onChange={(event) => setUserId(event.target.value)}
                placeholder="아이디를 입력하세요"
                required
              />
            </div>

            <div className="space-y-1.5">
              <label
                htmlFor="email"
                className="block text-sm font-medium text-gray-700"
              >
                이메일
              </label>
              <Input
                id="email"
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="example@email.com"
                required
              />
            </div>

            <button
              className="w-full bg-brand-primary text-white rounded-md py-2.5 text-sm font-semibold hover:bg-brand-primary/90 disabled:opacity-40 transition-colors"
              type="submit"
              disabled={isSubmitting}
            >
              {isSubmitting ? "발송 중..." : "인증코드 발송"}
            </button>
          </form>
        )}

        {step === 2 && (
          <form className="space-y-4" onSubmit={onSubmitCode}>
            <div className="text-xs text-gray-500">
              인증코드는 {expiresInMinutes ?? 10}분 동안 유효합니다.
            </div>
            <div className="space-y-1.5">
              <label
                htmlFor="code"
                className="block text-sm font-medium text-gray-700"
              >
                인증코드
              </label>
              <Input
                id="code"
                value={code}
                onChange={(event) => setCode(event.target.value)}
                placeholder="6자리 인증코드"
                required
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <button
                className="w-full bg-slate-100 text-slate-700 rounded-md py-2.5 text-sm font-semibold hover:bg-slate-200 transition-colors"
                type="button"
                onClick={() => setStep(1)}
                disabled={isSubmitting}
              >
                이전
              </button>
              <button
                className="w-full bg-brand-primary text-white rounded-md py-2.5 text-sm font-semibold hover:bg-brand-primary/90 disabled:opacity-40 transition-colors"
                type="submit"
                disabled={isSubmitting}
              >
                {isSubmitting ? "확인 중..." : "인증코드 확인"}
              </button>
            </div>
          </form>
        )}

        {step === 3 && (
          <form className="space-y-4" onSubmit={onSubmitReset}>
            <div className="space-y-1.5">
              <label
                htmlFor="newPassword"
                className="block text-sm font-medium text-gray-700"
              >
                새 비밀번호
              </label>
              <PasswordInput
                id="newPassword"
                visibilityLabel="새 비밀번호"
                autoComplete="new-password"
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
                placeholder="새 비밀번호를 입력하세요"
                required
                maxLength={20}
              />
              <PasswordChecklist value={newPassword} />
            </div>

            <div className="space-y-1.5">
              <label
                htmlFor="confirmPassword"
                className="block text-sm font-medium text-gray-700"
              >
                새 비밀번호 확인
              </label>
              <PasswordInput
                id="confirmPassword"
                visibilityLabel="새 비밀번호 확인"
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
                placeholder="새 비밀번호를 다시 입력하세요"
                required
                maxLength={20}
              />
              {confirmPassword && <p className={`text-xs ${newPassword === confirmPassword ? "text-green-700" : "text-red-600"}`}>
                {newPassword === confirmPassword ? "비밀번호가 일치합니다." : "비밀번호가 일치하지 않습니다."}
              </p>}
            </div>

            <button
              className="w-full bg-brand-primary text-white rounded-md py-2.5 text-sm font-semibold hover:bg-brand-primary/90 disabled:opacity-40 transition-colors"
              type="submit"
              disabled={isSubmitting}
            >
              {isSubmitting ? "변경 중..." : "비밀번호 재설정"}
            </button>
          </form>
        )}
      </div>
    </section>
  );
}
