/**
 * File Name   : sermonsView
 * Description : 설교 상세 (ArticleView Wrapper)
 */
import { Link } from "react-router-dom";
import { OfficialArticleView } from "../../officialArticleView";
import { Button, DetailPageShell } from "../../../common/ui";

export default function SermonsView() {
  const actions = (
    <div className="flex gap-2">
      <Button asChild variant="outline">
        <Link to="/worship/sermons">목록</Link>
      </Button>
    </div>
  );

  return (
    <DetailPageShell titleSuffix="상세" actions={actions}>
      <OfficialArticleView programId="PROGRAM_SERMONS" basePath="/worship/sermons" menuKey="DEFAULT" templateCode="DEFAULT" hideDefaultHeader />
    </DetailPageShell>
  );
}
