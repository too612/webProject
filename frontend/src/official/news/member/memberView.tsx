import { Link } from "react-router-dom";
import { OfficialArticleView } from "../../officialArticleView";
import { Button, DetailPageShell } from "../../../common/ui";
import {
  MEMBER_NEWS_BASE_PATH,
  MEMBER_NEWS_MENU_KEY,
  MEMBER_NEWS_TEMPLATE_CODE,
} from "./memberModel";

export default function MemberView() {
  const actions = (
    <Button asChild variant="outline">
      <Link to={MEMBER_NEWS_BASE_PATH}>목록</Link>
    </Button>
  );

  return (
    <DetailPageShell titleSuffix="상세" actions={actions}>
      <OfficialArticleView programId="PROGRAM_MEMBER" basePath={MEMBER_NEWS_BASE_PATH} menuKey={MEMBER_NEWS_MENU_KEY} templateCode={MEMBER_NEWS_TEMPLATE_CODE} hideDefaultHeader />
    </DetailPageShell>
  );
}
