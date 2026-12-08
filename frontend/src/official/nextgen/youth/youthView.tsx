import { OfficialArticleView } from "../../officialArticleView";
import { DetailPageShell } from "../../../common/ui";

export default function YouthView() {
  return (
    <DetailPageShell titleSuffix="상세">
      <OfficialArticleView programId="PROGRAM_YOUTH" basePath="/nextgen/youth" menuKey="YOUTH_GALLERY" templateCode="YOUTH_GALLERY" />
    </DetailPageShell>
  );
}
