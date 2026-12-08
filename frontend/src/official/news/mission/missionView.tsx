import { OfficialArticleView } from "../../officialArticleView";
import { DetailPageShell } from "../../../common/ui";

export default function MissionView() {
  return (
    <DetailPageShell titleSuffix="상세">
      <OfficialArticleView programId="PROGRAM_MISSION" basePath="/news/mission" menuKey="MISSION_GALLERY" templateCode="MISSION_GALLERY" />
    </DetailPageShell>
  );
}
