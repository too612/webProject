import { useCallback, useEffect, useState } from "react";
import { mypageNotificationsApi } from "./notificationsApi";
import { registerApi } from "../../../common/auth/register/registerApi";
import type { TermsPolicyItem } from "../../../common/auth/register/registerModel";
import { useWorkspaceDirty } from "../../../common/workspace/workspaceHook";
import {
  EMPTY_MYPAGE_NOTIFICATION_SETTINGS,
  type MypageNotificationSettings,
} from "./notificationsModel";

export function useMypageNotificationsPage() {
  const [settings, setSettings] = useState<MypageNotificationSettings>(
    EMPTY_MYPAGE_NOTIFICATION_SETTINGS,
  );
  const [initialSettings, setInitialSettings] =
    useState<MypageNotificationSettings>(EMPTY_MYPAGE_NOTIFICATION_SETTINGS);
  const [loading, setLoading] = useState(true);
  const [loaded, setLoaded] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [policy, setPolicy] = useState<TermsPolicyItem | null>(null);
  const [retry, setRetry] = useState(0);
  useWorkspaceDirty(
    JSON.stringify(settings) !== JSON.stringify(initialSettings),
  );

  useEffect(() => {
    let mounted = true;
    setLoading(true);
    setLoaded(false);
    setError("");

    Promise.all([mypageNotificationsApi.getNotificationSettings(), registerApi.getActiveTermsPolicies()])
      .then(([data, policies]) => {
        if (!mounted) return;
        setSettings(data);
        setInitialSettings(data);
        setPolicy(policies.MARKETING ?? null);
        setLoaded(true);
      })
      .catch((e) => {
        if (!mounted) return;
        const nextMessage =
          e instanceof Error ? e.message : "알림 설정을 불러오지 못했습니다.";
        setError(nextMessage);
        setSettings(EMPTY_MYPAGE_NOTIFICATION_SETTINGS);
        setInitialSettings(EMPTY_MYPAGE_NOTIFICATION_SETTINGS);
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });

    return () => {
      mounted = false;
    };
  }, [retry]);

  const handleToggle = useCallback((key: keyof MypageNotificationSettings) => {
    setSettings((prev) => ({ ...prev, [key]: !prev[key] }));
  }, []);

  const handleSave = useCallback(() => {
    if (settings.newsletter && !initialSettings.newsletter && !policy) {
      setError("현재 유효한 마케팅 동의 내용을 확인할 수 없습니다.");
      return;
    }
    setSaving(true);
    setError("");
    setMessage("");

    mypageNotificationsApi
      .updateNotificationSettings(settings, policy?.termsVersion)
      .then(() => {
        setInitialSettings(settings);
        setMessage("알림 설정이 저장되었습니다.");
      })
      .catch((e) => {
        const nextMessage =
          e instanceof Error ? e.message : "알림 설정을 저장하지 못했습니다.";
        setError(nextMessage);
      })
      .finally(() => {
        setSaving(false);
      });
  }, [settings, initialSettings, policy]);

  const handleReset = useCallback(() => {
    setSettings(initialSettings);
    setError("");
    setMessage("");
  }, [initialSettings]);

  return {
    settings,
    loading,
    loaded,
    saving,
    error,
    message,
    policy,
    retryLoad: () => setRetry((value) => value + 1),
    handleToggle,
    handleSave,
    handleReset,
  };
}
