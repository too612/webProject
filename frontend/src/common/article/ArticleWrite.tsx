import React, { Suspense, lazy, useEffect } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { toast } from "sonner";
import { useArticle } from "./ArticleHook";
import { attachmentApi, useAttachment } from "../../common/attachment";
import { getArticleTemplateConfig } from "./config";
import {
  WriteLayout,
  CommonFields,
  MetaFieldsBlock,
  AttachmentBlock,
  PasswordFields,
} from "./blocks";

const EditorBlock = lazy(() =>
  import("./blocks/EditorBlock").then((module) => ({
    default: module.EditorBlock,
  })),
);

export function ArticleWrite({
  templateCode,
  basePath,
}: Readonly<{ templateCode: string; basePath: string }>) {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const articleId = searchParams.get("rqstNo");
  const isEdit = Boolean(articleId);

  const {
    form,
    setForm,
    writeLoading,
    writeError,
    viewLoading,
    viewError,
    saveArticle,
    loadView,
    article,
  } = useArticle();
  const config = getArticleTemplateConfig(
    isEdit && article?.templateCode ? article.templateCode : templateCode,
  );
  const attachment = useAttachment();
  const editorDraftRef = React.useRef<string | null>(null);
  const hasDraftImages = React.useRef(false);
  const pendingImageUploads = React.useRef(0);
  const saving = React.useRef(false);
  const [imageUploads, setImageUploads] = React.useState(0);
  const [discardingDraft, setDiscardingDraft] = React.useState(false);

  // ★ 배너 전용: 유형 선택 (라디오 버튼)
  const isBanner = config.menuKey === "BANNER";
  const [bannerType, setBannerType] = React.useState<"POPUP" | "SLIDE">(
    templateCode as "POPUP" | "SLIDE",
  );

  // 수정 데이터 로드
  useEffect(() => {
    if (isEdit && articleId) {
      loadView(Number(articleId));
    }
  }, [isEdit, articleId]);

  // 신규 작성 시 URL query params에서 초기 metadata 바인딩
  useEffect(() => {
    if (!isEdit) {
      const defaultMetadata = Object.fromEntries(
        config.write.extraFields
          .filter((field) => field.defaultValue !== undefined)
          .map((field) => [field.key, field.defaultValue]),
      );
      const groupKeyParam = searchParams.get("groupKey");
      setForm((prev) => ({
        ...prev,
        metadata: {
          ...defaultMetadata,
          ...prev.metadata,
          ...(groupKeyParam ? { groupKey: groupKeyParam } : {}),
        },
      }));
    }
  }, [isEdit, searchParams, setForm]);

  // article -> form 매핑
  useEffect(() => {
    if (isEdit && article) {
      let metadata = {};
      try {
        metadata =
          typeof article.metadata === "string"
            ? JSON.parse(article.metadata)
            : article.metadata || {};
      } catch {
        metadata = {};
      }

      setForm({
        title: article.title ?? "",
        author: article.authorId ?? "",
        content: article.contentHtml ?? "",
        password: "",
        confirmPassword: "",
        secret: article.isSecret ?? false,
        menuKey: article?.menuKey ?? config.menuKey,
        templateCode: config.templateCode,
        metadata: metadata,
      });

      if (isBanner) {
        setBannerType(article.templateCode as "POPUP" | "SLIDE");
      }

      if (article.fileList?.length) {
        attachment.reset(
          article.fileList.map((f: any) => ({
            fileId: f.fileId,
            orgFileNm: f.orgFileNm ?? f.storedFileNm,
            fileSize: f.fileSize,
          })),
        );
      }
    }
  }, [isEdit, article]);

  const updateMetadata = (key: string, value: any) => {
    setForm((prev) => ({
      ...prev,
      metadata: { ...prev.metadata, [key]: value },
    }));
  };

  // ★ 에디터 이미지 업로드 핸들러
  const handleImageUpload = async (file: File): Promise<string> => {
    if (saving.current || discardingDraft) {
      throw new Error("저장 또는 취소 처리 중에는 이미지를 업로드할 수 없습니다.");
    }
    if (!articleId && !editorDraftRef.current) {
      const random = Array.from(crypto.getRandomValues(new Uint8Array(16)), (value) =>
        value.toString(16).padStart(2, "0"),
      ).join("");
      editorDraftRef.current = `draft-${random.slice(0, 8)}-${random.slice(8, 12)}-${random.slice(12, 16)}-${random.slice(16, 20)}-${random.slice(20)}`;
    }
    const refId = articleId || editorDraftRef.current!;
    pendingImageUploads.current += 1;
    setImageUploads(pendingImageUploads.current);
    try {
      const result = await attachmentApi.upload(file, "post", refId, "editor");
      if (!articleId) hasDraftImages.current = true;
      return `/api/common/files/${result.fileId}/download`;
    } finally {
      pendingImageUploads.current -= 1;
      setImageUploads(pendingImageUploads.current);
    }
  };

  const handleCancel = async () => {
    if (pendingImageUploads.current > 0 || saving.current || discardingDraft) return;
    setDiscardingDraft(true);
    try {
      if (!isEdit && hasDraftImages.current && editorDraftRef.current) {
        await attachmentApi.discardDraft(editorDraftRef.current);
      }
      navigate(basePath);
    } catch (error) {
      console.error("임시 이미지 정리 실패:", error);
      toast.error("임시 이미지 정리에 실패했습니다. 다시 취소해주세요.");
    } finally {
      setDiscardingDraft(false);
    }
  };

  const handleAddFiles = (files: File[]) => {
    attachment.addFiles(files);
  };

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (pendingImageUploads.current > 0) {
      toast.warning("이미지 업로드 완료 후 저장해주세요.");
      return;
    }
    if (saving.current || discardingDraft) return;

    // ★ 배너인 경우 templateCode를 bannerType으로 덮어쓰기
    const finalTemplateCode = isBanner ? bannerType : config.templateCode;

    if (!form.title) {
      toast.warning("제목을 입력해주세요.");
      return;
    }
    if (config.write.features.useAuthor && !form.author) {
      toast.warning("작성자를 입력해주세요.");
      return;
    }
    const missingExtraField = config.write.extraFields.find(
      (field) => field.required && !form.metadata?.[field.key],
    );
    if (missingExtraField) {
      toast.warning(`${missingExtraField.label}을(를) 선택해주세요.`);
      return;
    }
    if (config.write.features.usePassword && !form.password) {
      toast.warning("비밀번호를 입력해주세요.");
      return;
    }
    if (form.password && form.password.length < 4) {
      toast.warning("비밀번호는 4자 이상이어야 합니다.");
      return;
    }
    if (form.password !== form.confirmPassword) {
      toast.warning("비밀번호가 일치하지 않습니다.");
      return;
    }

    try {
      saving.current = true;
      const payload: any = {
        title: form.title,
        cont: form.content,
        rqstId: form.author,
        menuKey: isEdit ? (article?.menuKey ?? config.menuKey) : config.menuKey,
        templateCode: finalTemplateCode,
        secret: form.secret,
        password: form.password,
        metadata: JSON.stringify(form.metadata),
        // ★ 배너용 추가 필드
        popupDismissOption: form.metadata?.popupDismissOption || "DAY",
        deletedFileIds: attachment.deletedFileIds,
        editorDraftRef: !isEdit && hasDraftImages.current ? editorDraftRef.current : undefined,
        attachmentMaxFiles:
          config.write.features.useAttachment === "single-image"
            ? 1
            : config.write.attachmentLimits?.maxFiles,
      };

      const formData = new FormData();

      if (isEdit && articleId) {
        payload.postId = Number(articleId);
        formData.append("postId", String(payload.postId));
      }

      formData.append(
        "request",
        new Blob([JSON.stringify(payload)], { type: "application/json" }),
      );

      attachment.newFiles.forEach((f: File) => {
        formData.append("files", f);
      });

      await saveArticle(formData, isEdit, payload.postId);

      toast.success(isEdit ? "수정 완료" : "등록 완료");
      navigate(basePath);
    } catch (error) {
      console.error("저장 실패:", error);
      toast.error("저장 중 오류가 발생했습니다.");
    } finally {
      saving.current = false;
    }
  };

  const features = config.write.features;
  const isLoading = writeLoading;
  const loadFailed = isEdit && Boolean(viewError);
  const isSingleImage = features.useAttachment === "single-image";
  const showAttachment =
    features.useAttachment === "multiple" ||
    features.useAttachment === "single-image";

  return (
    <WriteLayout
      onSubmit={onSubmit}
      onCancel={handleCancel}
      submitDisabled={imageUploads > 0 || discardingDraft || loadFailed}
      cancelDisabled={imageUploads > 0 || discardingDraft}
      error={viewError ?? writeError}
      onRetry={isEdit ? () => loadView(Number(articleId)) : undefined}
      loading={isLoading || (isEdit && viewLoading)}
    >
      {imageUploads > 0 && (
        <p role="status" className="text-sm text-slate-500">
          이미지 업로드 중입니다. 완료 후 저장하거나 취소할 수 있습니다.
        </p>
      )}
      {/* ★ 배너 유형 선택 (라디오 버튼) */}
      {isBanner && (
        <div className="border border-slate-200 rounded-md p-4 bg-slate-50/60">
          <span className="block text-sm font-medium text-gray-700 mb-2">
            배너 유형 선택
          </span>
          <div className="flex gap-6">
            <label className="inline-flex items-center gap-2 text-sm cursor-pointer">
              <input
                type="radio"
                name="bannerType"
                value="POPUP"
                checked={bannerType === "POPUP"}
                onChange={(e) =>
                  setBannerType(e.target.value as "POPUP" | "SLIDE")
                }
              />
              <span>팝업</span>
            </label>
            <label className="inline-flex items-center gap-2 text-sm cursor-pointer">
              <input
                type="radio"
                name="bannerType"
                value="SLIDE"
                checked={bannerType === "SLIDE"}
                onChange={(e) =>
                  setBannerType(e.target.value as "POPUP" | "SLIDE")
                }
              />
              <span>슬라이드</span>
            </label>
          </div>
        </div>
      )}

      <CommonFields
        form={form}
        setForm={setForm}
        useAuthor={features.useAuthor}
        useSecret={features.useSecret}
        isEdit={isEdit}
      />

      {config.write.extraFields.length > 0 && (
        <MetaFieldsBlock
          fields={config.write.extraFields}
          metadata={form.metadata}
          updateMetadata={updateMetadata}
        />
      )}

      {features.useEditor && (
        <Suspense
          fallback={
            <div className="py-10 text-sm text-slate-400">
              에디터를 불러오는 중...
            </div>
          }
        >
          <EditorBlock
            value={form.content}
            onChange={(v: string) =>
              setForm((prev) => ({ ...prev, content: v }))
            }
            onImageUpload={handleImageUpload}
          />
        </Suspense>
      )}

      {showAttachment && (
        <AttachmentBlock
          existingFiles={attachment.existingFiles}
          newFiles={attachment.newFiles}
          onAdd={handleAddFiles}
          onRemoveExisting={attachment.removeExisting}
          onRemoveNew={attachment.removeNew}
          maxFiles={config.write.attachmentLimits?.maxFiles}
          maxFileSize={config.write.attachmentLimits?.maxFileSize}
          allowedExtensions={config.write.attachmentLimits?.allowedExtensions}
          singleImage={isSingleImage}
        />
      )}

      {features.usePassword && (
        <PasswordFields
          password={form.password}
          confirmPassword={form.confirmPassword}
          setForm={setForm}
        />
      )}
    </WriteLayout>
  );
}
