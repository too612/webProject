import { useCallback, useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { toast } from "sonner";
import { authApi } from "./authApi";
import { useAuthStore } from "./authStore";
import { getApiErrorMessage } from "../api/apiError";

export function useAuthPermission(programId: string) {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const authRevision = useAuthStore((state) => state.authRevision);
  const location = useLocation();
  const [attempt, setAttempt] = useState(0);
  const key = `${authRevision}:${location.key}:${programId}:${attempt}`;
  const [state, setState] = useState<{ key: string; actions: string[]; loading: boolean; error: string | null }>({
    key: "", actions: [], loading: true, error: null,
  });
  const reload = useCallback(() => setAttempt((value) => value + 1), []);

  useEffect(() => {
    if (!isAuthenticated) return;
    let active = true;
    setState({ key, actions: [], loading: true, error: null });
    authApi.getProgramPermission(programId).then((permission) => {
      if (active) setState({ key, actions: permission.actions ?? [], loading: false, error: null });
    }).catch((error: unknown) => {
      if (!active) return;
      const message = getApiErrorMessage(error, "화면 권한을 확인하지 못했습니다. 다시 시도해 주세요.");
      setState({ key, actions: [], loading: false, error: message });
      toast.error(message);
    });
    return () => { active = false; };
  }, [isAuthenticated, key, programId]);

  const ready = isAuthenticated && state.key === key && !state.loading && !state.error;
  const allows = (action: string) => Boolean(ready && state.actions.includes(action));
  // Existing official screens use these UI commands; new screens use the exact action code.
  const hasAction = (action: string) => {
    if (action === "cancel") return true;
    if (action === "edit" || action === "save") return allows("CREATE") || allows("UPDATE");
    if (action === "delete") return allows("DELETE");
    return allows(action);
  };

  return {
    hasAction,
    canRead: allows("READ"), canWrite: allows("CREATE"), canUpdate: allows("UPDATE"),
    canDelete: allows("DELETE"), canExcel: allows("EXPORT_EXCEL"), canPdf: allows("EXPORT_PDF"),
    isOpen: Boolean(ready && state.actions.length),
    loading: isAuthenticated && (state.key !== key || state.loading),
    error: isAuthenticated && state.key === key ? state.error : null,
    reload,
  };
}
