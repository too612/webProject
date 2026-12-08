import { OfficialArticleView } from "../../officialArticleView";
import { DetailPageShell } from "../../../common/ui";

export default function SchoolView() {
  return (
    <DetailPageShell titleSuffix="상세">
      <OfficialArticleView programId="PROGRAM_SCHOOL" basePath="/nextgen/school" menuKey="SCHOOL_GALLERY" templateCode="SCHOOL_GALLERY" />
    </DetailPageShell>
  );
}
