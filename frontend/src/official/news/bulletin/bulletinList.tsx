/**
 * File Name   : bulletinList
 * Description : 주보 목록 (ArticleList Wrapper)
 * -----------------------------------------------------------------------------
 * SINGLE_IMAGE 템플릿을 사용하여 갤러리형 목록으로 표시합니다.
 * ★ 관리 모드 활성화 (수정/삭제 버튼 표시)
 */
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { toast } from "sonner";
import { ArticleList } from "../../../common/article";
import { ImageLightbox } from "../../../common/article/ImageLightbox";
import type { ArticleItem } from "../../../common/article/ArticleModel";
import { articleApi } from "../../../common/article/ArticleApi";
import { Button, ListPageShell } from "../../../common/ui";
import { useAuthPermission } from "../../../common/auth/authPermission";

export default function BulletinList() {
  const navigate = useNavigate();
  const { hasAction } = useAuthPermission("PROGRAM_BULLETIN");

  // 레이어 팝업 상태
  const [lightboxState, setLightboxState] = useState<{
    isOpen: boolean;
    items: ArticleItem[];
    initialIndex: number;
  }>({
    isOpen: false,
    items: [],
    initialIndex: 0,
  });

  // 갤러리 아이템 클릭 (레이어 팝업 열기)
  const handleGalleryItemClick = (
    item: ArticleItem,
    allItems: ArticleItem[],
  ) => {
    const index = allItems.findIndex((galleryItem) => galleryItem.articleId === item.articleId);
    setLightboxState({
      isOpen: true,
      items: allItems,
      initialIndex: Math.max(index, 0),
    });
  };

  // 수정 버튼 클릭
  const handleEditClick = (item: ArticleItem) => {
    navigate(`/news/bulletin/write?rqstNo=${item.articleId}`);
  };

  // 삭제 버튼 클릭
  const handleDeleteClick = async (item: ArticleItem) => {
    if (!window.confirm(`"${item.title}" 게시글을 삭제하시겠습니까?`)) return;
    try {
      await articleApi.delete(item.articleId);
      toast.success("삭제되었습니다.");
      window.location.reload();
    } catch {
      toast.error("삭제에 실패했습니다.");
    }
  };

  const actions = (
    hasAction("CREATE") && <Button asChild>
      <Link to="/news/bulletin/write">주보 등록</Link>
    </Button>
  );

  return (
    <>
      <ListPageShell actions={actions}>
        <ArticleList menuKey="SINGLE_IMAGE" templateCode="SINGLE_IMAGE" basePath="/news/bulletin" onGalleryItemClick={handleGalleryItemClick} onGalleryEditClick={hasAction("UPDATE") ? handleEditClick : undefined} onGalleryDeleteClick={hasAction("DELETE") ? handleDeleteClick : undefined} hideDefaultWriteButton />
      </ListPageShell>

      {/* 레이어 팝업 */}
      <ImageLightbox items={lightboxState.items} initialIndex={lightboxState.initialIndex} isOpen={lightboxState.isOpen} onClose={() => setLightboxState({ isOpen: false, items: [], initialIndex: 0 }) } />
    </>
  );
}
