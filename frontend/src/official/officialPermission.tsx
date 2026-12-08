import type { ReactNode } from "react";
import { useSearchParams } from "react-router-dom";
import { useAuthPermission } from "../common/auth/authPermission";

export function OfficialAction({ programId, action, children }: Readonly<{
  programId: string;
  action: "CREATE" | "UPDATE" | "DELETE";
  children: ReactNode;
}>) {
  const { hasAction } = useAuthPermission(programId);
  return hasAction(action) ? children : null;
}

export function OfficialArticleWrite({ programId, children }: Readonly<{
  programId: string;
  children: ReactNode;
}>) {
  const [params] = useSearchParams();
  const permission = useAuthPermission(programId);
  if (permission.loading) return <p role="status">권한을 확인하고 있습니다.</p>;
  if (permission.error) return <div role="alert">{permission.error} <button type="button" onClick={permission.reload}>다시 시도</button></div>;
  if (!permission.hasAction(params.get("rqstNo") ? "UPDATE" : "CREATE")) {
    return <p role="alert">이 작업을 수행할 권한이 없습니다.</p>;
  }
  return children;
}
