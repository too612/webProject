import { useMypageNotificationsPage } from "./notificationsHook";
import { ActionButton, Button } from "../../../common/ui";
import { WorkspaceActions } from "../../../common/workspace/workspaceHook";

export default function NotificationsPage() {
  const {
    settings,
    loading,
    loaded,
    saving,
    error,
    message,
    policy,
    retryLoad,
    handleToggle,
    handleSave,
    handleReset,
  } = useMypageNotificationsPage();

  return (
    <div className="space-y-5">
      <WorkspaceActions>
        <ActionButton
          action="save"
          loading={saving}
          disabled={loading || saving || !loaded}
          onClick={handleSave}
        />
        <Button
          variant="outline"
          onClick={handleReset}
          disabled={loading || saving}
        >
          취소
        </Button>
      </WorkspaceActions>
      <div className="space-y-1">
        <h2 className="text-lg font-bold text-brand-dark">알림 설정</h2>
        <p className="text-sm text-gray-500">마케팅 정보 수신 동의를 관리합니다.</p>
      </div>

      {error && (
        <div className="text-sm text-red-600 bg-red-50 rounded-lg px-4 py-3">
          {error}
          <button type="button" className="ml-3 underline" onClick={retryLoad}>다시 불러오기</button>
        </div>
      )}
      {message && (
        <div className="text-sm text-emerald-700 bg-emerald-50 rounded-lg px-4 py-3">
          {message}
        </div>
      )}

      <div className="bg-white rounded-panel shadow-panel border border-gray-100 p-6 space-y-4">
        {loading ? (
          <p className="text-center text-sm text-gray-400 py-8">
            불러오는 중...
          </p>
        ) : (
            <div
              className="flex items-center justify-between gap-4 py-3 border-b border-gray-100 last:border-b-0"
            >
              <div>
                <h3 className="text-sm font-medium text-gray-800">
                  마케팅 정보 수신 동의
                </h3>
                <p className="text-xs text-gray-500 mt-0.5">선택 동의이며 언제든 철회할 수 있습니다.</p>
                {policy && <div className="mt-3 max-h-48 overflow-y-auto whitespace-pre-line text-xs text-gray-600">{policy.content}</div>}
              </div>
              <button
                type="button"
                role="switch"
                aria-label="마케팅 정보 수신 동의"
                aria-checked={settings.newsletter}
                onClick={() => handleToggle("newsletter")}
                disabled={saving || !loaded}
                className={`relative inline-flex h-6 w-11 shrink-0 rounded-full transition-colors ${settings.newsletter ? "bg-brand-primary" : "bg-gray-300"} disabled:opacity-50`}
              >
                <span
                  className={`absolute top-0.5 left-0.5 h-5 w-5 rounded-full bg-white shadow transition-transform ${settings.newsletter ? "translate-x-5" : "translate-x-0"}`}
                />
              </button>
            </div>
        )}
      </div>
    </div>
  );
}
