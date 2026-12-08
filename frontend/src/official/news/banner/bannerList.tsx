/**
 * File Name   : bannerList
 * Description : 배너 관리 (팝업/슬라이드 통합)
 */
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { toast } from "sonner";
import { ArticleList } from "../../../common/article";
import { articleApi } from "../../../common/article/ArticleApi";
import type { ArticleItem } from "../../../common/article/ArticleModel";
import { useArticle } from "../../../common/article/ArticleHook";
import { Button, ListPageShell } from "../../../common/ui";
import { useAuthPermission } from "../../../common/auth/authPermission";

export default function BannerList() {
  const { hasAction } = useAuthPermission("PROGRAM_BANNER");
  const [refreshKey, setRefreshKey] = useState(0);
  const navigate = useNavigate();
  const { loadList, page, searchType, keyword } = useArticle();
  const [filterType, setFilterType] = useState<"POPUP" | "SLIDE">("SLIDE");

  const handleEditClick = (item: ArticleItem) => {
    navigate(`/news/banner/write?rqstNo=${item.articleId}`);
  };

  const handleDeleteClick = async (item: ArticleItem) => {
    if (!window.confirm(`"${item.title}" 배너를 삭제하시겠습니까?`)) return;
    try {
      await articleApi.delete(item.articleId);
      toast.success("삭제되었습니다.");
      loadList({
        page,
        menuKey: "BANNER",
        templateCode: filterType,
        searchType: searchType || undefined,
        keyword: keyword || undefined,
      });
    } catch {
      toast.error("삭제에 실패했습니다.");
    }
  };

  // 슬라이드 배너 순서를 위/아래 버튼으로 변경한다.
  const handleReorderSlides = async (newItems: ArticleItem[]) => {
    const slideIds = newItems.map((item) => item.articleId);
    try {
      await articleApi.reorderSlides(slideIds);
      setRefreshKey((previousKey) => previousKey + 1);
      toast.success("순서가 변경되었습니다.");
      loadList({
        page,
        menuKey: "BANNER",
        templateCode: filterType,
        searchType: searchType || undefined,
        keyword: keyword || undefined,
      });
    } catch {
      toast.error("순서 변경에 실패했습니다.");
    }
  };

  const handleFilterChange = (type: "POPUP" | "SLIDE") => {
    setFilterType(type);
    loadList({
      page: 0,
      menuKey: "BANNER",
      templateCode: type,
      searchType: searchType || undefined,
      keyword: keyword || undefined,
    });
  };

  const actions = (
    hasAction("CREATE") && <Button asChild>
      <Link to={`/news/banner/write?type=${filterType}`}>배너등록</Link>
    </Button>
  );

  // 배너 유형 필터를 목록 헤더 오른쪽에 표시한다.
  const headerExtra = (
    <div className="flex items-center gap-4 bg-white border border-slate-200 rounded-md px-4 py-2.5">
      <span className="text-sm font-medium text-slate-600">배너유형</span>
      <div className="flex gap-4">
        <label className="inline-flex items-center gap-1.5 text-sm cursor-pointer">
          <input type="radio" name="filterType" value="POPUP" checked={filterType === "POPUP"} onChange={() => handleFilterChange("POPUP")} />
          <span className="inline-block w-2 h-2 rounded-full bg-purple-500" />
          <span>팝업</span>
        </label>
        <label className="inline-flex items-center gap-1.5 text-sm cursor-pointer">
          <input type="radio" name="filterType" value="SLIDE" checked={filterType === "SLIDE"} onChange={() => handleFilterChange("SLIDE")} />
          <span className="inline-block w-2 h-2 rounded-full bg-blue-500" />
          <span>슬라이드</span>
        </label>
      </div>
    </div>
  );

  return (
    <ListPageShell actions={actions}>
      <ArticleList menuKey="BANNER" templateCode={filterType} basePath="/news/banner" onGalleryEditClick={hasAction("UPDATE") ? handleEditClick : undefined} onGalleryDeleteClick={hasAction("DELETE") ? handleDeleteClick : undefined} onReorderSlides={hasAction("UPDATE") ? handleReorderSlides : undefined} enableDragDrop={filterType === "SLIDE" && hasAction("UPDATE")} refreshKey={refreshKey} hideDefaultWriteButton headerExtra={headerExtra} />
    </ListPageShell>
  );
}
