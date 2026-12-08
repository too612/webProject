import type { ComponentProps } from "react";
import { ArticleView } from "../common/article/ArticleView";
import { useAuthPermission } from "../common/auth/authPermission";

export function OfficialArticleView({
  programId,
  ...props
}: Readonly<ComponentProps<typeof ArticleView> & { programId: string }>) {
  const { hasAction } = useAuthPermission(programId);
  return <ArticleView {...props} actionPermissions={{
    create: hasAction("CREATE"),
    update: hasAction("UPDATE"),
    delete: hasAction("DELETE"),
  }} />;
}
