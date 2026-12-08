/**
 * File Name   : pastorPage
 * Description : 목회자소개 조회/편집 화면
 * -----------------------------------------------------------------------------
 * React 단일 컴포넌트 기준으로 초기화, 라이프사이클, 로직, 이벤트, 렌더링 섹션을 구분한다.
 */

// React
import { Suspense, lazy, useCallback, useEffect, useRef, useState } from "react";

// 공통 기능
import { AsyncFeedback, Button, DetailPageShell } from "@/common/ui";
import { useAuthPermission } from "@/common/auth/authPermission";
import { Attachment, attachmentApi, useAttachment } from "@/common/attachment";
import EditorViewer from "@/common/editor/editorViewer";

// 목회자 업무 기능
import { usePastorProfile } from "./pastorHook";
import {
  INITIAL_FORM,
  resolveDisplayMode,
  toForm,
  toSaveRequest,
  type PastorDisplayMode,
  type PastorForm,
  type PastorInfo,
} from "./pastorModel";

const LazyEditor = lazy(() => import("@/common/editor/editor"));
const PASTOR_MAX_FILES = 1;

/****************************************************************************************************
 * component method (state, hook 초기화)
 ****************************************************************************************************/

/**
 * 목회자 소개 화면의 진입 컴포넌트다.
 * 상태와 표시값을 준비하고, 화면 진입 처리와 사용자 이벤트를 정의한 뒤 JSX를 반환한다.
 * 조회·저장·삭제는 usePastorProfile, 첨부 선택 상태는 useAttachment에 위임한다.
 */
export default function PastorPage() {
  const pastor = usePastorProfile();

  // 조회 결과와 작업 상태
  const { info, loading, isProfileReady, loadError, error, successMessage } = pastor;

  // 조회·저장·삭제 함수
  const { loadProfile, saveProfile, removeProfile, clearActionMessages } = pastor;

  // 편집 여부와 편집 중인 값은 조회 결과(info)와 별도로 관리한다.
  const [isEditMode, setIsEditMode] = useState(false);
  const [form, setForm] = useState<PastorForm>(INITIAL_FORM);
  const [validationMessage, setValidationMessage] = useState<string | null>(null);

  // 상태가 다시 반영되기 전 저장하더라도 에디터의 마지막 입력값을 사용한다.
  const latestIntroductionRef = useRef<string>(
    INITIAL_FORM.introduction,
  );

  // 기존 파일, 새 파일과 삭제 대상을 관리한다.
  const profileImageAttachment = useAttachment();
  const resetAttachments = profileImageAttachment.reset;

  // 버튼을 표시하거나 활성화할 때 사용할 화면 권한을 확인한다.
  const permission = useAuthPermission("PROGRAM_PASTOR");
  const saveAction = info ? "UPDATE" : "CREATE";
  const canEdit = permission.hasAction(saveAction);
  const canSave = permission.hasAction(saveAction);
  const canDeleteAction = permission.hasAction("DELETE");

  // 현재 상태를 바탕으로 화면에 표시할 방식, 이미지 URL, 스타일을 계산한다.
  const selectedDisplayMode = resolveDisplayMode(form.displayMode);
  const isSingleImageMode = selectedDisplayMode === "single-image";
  let viewImageSrc: string | null = null;
  if (info?.fileList && info.fileList.length > 0) {
    viewImageSrc = attachmentApi.buildDownloadUrl(info.fileList[0].fileId);
  }

  let messageStyle = "bg-green-50 text-green-700 border border-green-100";
  if (error || validationMessage) {
    messageStyle = "bg-red-50 text-red-700 border border-red-100";
  }

  const defaultOptionStyle = "border-slate-200 hover:border-slate-300";
  const selectedOptionStyle = "border-brand-primary bg-brand-primary/5";
  let singleOptionStyle = defaultOptionStyle;
  let splitOptionStyle = defaultOptionStyle;
  let imageLabel = "담임목사 이미지";
  if (isSingleImageMode) {
    singleOptionStyle = selectedOptionStyle;
    imageLabel = "단일 소개 이미지";
  }
  if (selectedDisplayMode === "split-editor-image") {
    splitOptionStyle = selectedOptionStyle;
  }

  /****************************************************************************************************
   * initial/lifecycle method (onload 및 데이터 동기화)
   ****************************************************************************************************/

  // 조회 결과와 편집 취소에 동일한 폼·첨부 복원 방식을 사용한다.
  const resetEditForm = useCallback((profile: PastorInfo | null) => {
    const restoredForm = toForm(profile);
    setForm(restoredForm);
    latestIntroductionRef.current = restoredForm.introduction;
    resetAttachments(profile?.fileList ?? []);
  }, [resetAttachments]);

  // 화면이 처음 반영된 뒤 프로필을 조회한다.
  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  // 조회 결과가 바뀌면 편집 폼과 첨부 상태를 조회된 값으로 동기화한다.
  useEffect(() => {
    resetEditForm(info);
  }, [info, resetEditForm]);

  /****************************************************************************************************
   * event method (버튼/저장/삭제/취소 등 사용자 액션)
   ****************************************************************************************************/

  /**
   * 선택한 노출 방식을 폼에 반영한다.
   */
  const handleDisplayModeChange = (displayMode: PastorDisplayMode) => {
    setForm((prev) => ({ ...prev, displayMode }));
  };

  /**
   * 소개글을 폼과 저장 시 사용할 최신값에 반영한다.
   */
  const handleIntroductionChange = (introduction: string) => {
    latestIntroductionRef.current = introduction;
    setForm((prev) => ({ ...prev, introduction }));
  };

  /**
   * 이전 작업 메시지를 지우고 편집 모드로 전환한다.
   */
  const handleEditStart = () => {
    setValidationMessage(null);
    clearActionMessages();
    setIsEditMode(true);
  };

  /**
   * 편집 모드를 종료하고 폼을 마지막 조회값으로 복원한다. 서버에 변경을 저장하지 않는다.
   */
  const handleEditCancel = () => {
    setValidationMessage(null);
    clearActionMessages();
    setIsEditMode(false);
    resetEditForm(info);
  };

  /**
   * 저장 요청을 준비하고 단일 이미지 조건을 확인한 뒤 프로필과 첨부 변경을 저장한다.
   * 저장 성공 시 편집을 종료한다. 재조회 실패 시에는 조회를 재시도하도록 안내한다.
   */
  const handleSave = async () => {
    setValidationMessage(null);
    clearActionMessages();

    if (
      selectedDisplayMode === "single-image" &&
      profileImageAttachment.existingFiles.length === 0 &&
      profileImageAttachment.newFiles.length === 0
    ) {
      setValidationMessage(
        "단일이미지 모드에서는 이미지를 1개 이상 등록해 주세요.",
      );
      return;
    }

    const request = toSaveRequest({
      ...form,
      introduction: latestIntroductionRef.current,
    }, PASTOR_MAX_FILES);

    try {
      await saveProfile(
        request,
        profileImageAttachment.newFiles,
        profileImageAttachment.deletedFileIds,
      );
      setIsEditMode(false);
    } catch {
      // usePastorProfile.error에서 메시지를 보여준다.
    }
  };

  /**
   * 등록된 프로필의 삭제를 확인받고 삭제 성공 시 편집을 종료한다.
   * 실패하면 폼을 유지하고 Hook의 error로 오류를 표시한다.
   */
  const handleDelete = async () => {
    if (!info) {
      return;
    }
    if (!window.confirm("담임목사 정보를 삭제하시겠습니까?")) {
      return;
    }

    try {
      await removeProfile();
      setIsEditMode(false);
      setForm(INITIAL_FORM);
      setValidationMessage(null);
    } catch {
      // usePastorProfile.error에서 메시지를 보여준다.
    }
  };

  /****************************************************************************************************
   * render method (조회 모드/편집 모드 UI 렌더링)
   ****************************************************************************************************/

  const actions = (
    <div className="flex items-center gap-2">
      {/* 조회·편집 상태에 맞는 버튼 */}
      {!isEditMode && canEdit && (
        <Button data-action={saveAction} onClick={handleEditStart} disabled={loading || !isProfileReady}>
          편집
        </Button>
      )}
      {isEditMode && (
        <>
          {canSave && (
            <Button data-action={saveAction} onClick={handleSave} disabled={loading}>
              저장
            </Button>
          )}
          <Button data-action="cancel" variant="outline" onClick={handleEditCancel} disabled={loading}>
            취소
          </Button>
          {info && canDeleteAction && (
            <Button data-action="DELETE" variant="destructive" onClick={handleDelete} disabled={loading || !canDeleteAction}>
              삭제
            </Button>
          )}
        </>
      )}
    </div>
  );

  return (
    <DetailPageShell actions={actions}>
      <AsyncFeedback error={permission.error ?? ""} onRetry={permission.reload} />
      {/* 조회 상태와 작업 메시지 */}
      {!isEditMode && (
        <AsyncFeedback loading={loading && !isProfileReady} loadingMessage="담임목사 정보를 불러오는 중..." error={loadError ?? ""} onRetry={() => { void loadProfile(); }} />
      )}

      {(error || validationMessage || successMessage) && (
        <div className={`rounded-none px-4 py-3 text-sm ${messageStyle}`}>
          {error ?? validationMessage ?? successMessage}
        </div>
      )}

      {/* 조회 화면 */}
      {!isEditMode && isProfileReady && (
        <PastorProfileView isSingleImageMode={isSingleImageMode} viewImageSrc={viewImageSrc} introduction={info?.introduction ?? ""} chiefName={info?.chiefName} />
      )}

      {/* 편집 화면 */}
      {isEditMode && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 rounded-none border border-slate-100 bg-slate-50/60 p-5 md:p-6">
          <div className="space-y-2 text-sm md:col-span-2">
            <div className="flex items-center justify-between gap-3 flex-wrap">
              <span className="text-slate-700 font-semibold">
                노출 방식 선택
              </span>
              <span className="text-xs text-slate-500">
                운영 편의에 맞는 방식으로 선택하세요.
              </span>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <label htmlFor="displayModeSingle" className={`flex items-start gap-3 rounded-md border bg-white px-4 py-3 cursor-pointer transition-colors ${singleOptionStyle}`}>
                <input id="displayModeSingle" aria-label="통합 이미지형 노출 방식" type="radio" name="displayMode" value="single-image" checked={selectedDisplayMode === "single-image"} onChange={() => handleDisplayModeChange("single-image")} className="mt-0.5" />
                <span className="leading-relaxed">
                  <span className="font-semibold text-slate-800">
                    통합 이미지형
                  </span>
                  <span className="block text-slate-500 text-xs mt-1">
                    교회소개와 담임목사 내용을 이미지 1장으로 등록해 전체 영역에
                    크게 노출합니다.
                  </span>
                </span>
              </label>
              <label htmlFor="displayModeSplit" className={`flex items-start gap-3 rounded-md border bg-white px-4 py-3 cursor-pointer transition-colors ${splitOptionStyle}`}>
                <input id="displayModeSplit" aria-label="분리 편집형 노출 방식" type="radio" name="displayMode" value="split-editor-image" checked={selectedDisplayMode === "split-editor-image"} onChange={() => handleDisplayModeChange("split-editor-image")} className="mt-0.5" />
                <span className="leading-relaxed">
                  <span className="font-semibold text-slate-800">
                    분리 편집형
                  </span>
                  <span className="block text-slate-500 text-xs mt-1">
                    소개글은 직접 편집하고, 담임목사 이미지는 별도로 업로드해
                    현재 레이아웃으로 노출합니다.
                  </span>
                </span>
              </label>
            </div>
          </div>

          {selectedDisplayMode === "split-editor-image" && (
            <div className="space-y-1 text-sm md:col-span-2">
              <span className="text-slate-600 font-medium">소개</span>
              <Suspense fallback={<div className="w-full min-h-40 border border-slate-300 rounded-none bg-white px-3 py-2.5 text-sm text-slate-500">에디터 불러오는 중...</div>}>
                <LazyEditor value={form.introduction ?? ""} onChange={handleIntroductionChange} />
              </Suspense>
            </div>
          )}

          <div className="space-y-1 text-sm md:col-span-2">
            <span className="text-slate-600 font-medium">
              {imageLabel}
            </span>
            <Attachment existingFiles={profileImageAttachment.existingFiles} newFiles={profileImageAttachment.newFiles} onAdd={(files) => profileImageAttachment.addFiles(files)} onRemoveExisting={(fileId) => profileImageAttachment.removeExisting(fileId)} onRemoveNew={(index) => profileImageAttachment.removeNew(index)} accept=".jpg,.jpeg,.png,.gif,.webp" maxFiles={PASTOR_MAX_FILES} maxFileSize={20 * 1024 * 1024} />
          </div>
        </div>
      )}
    </DetailPageShell>
  );
}

/****************************************************************************************************
 * view component method (조회 전용 화면)
 ****************************************************************************************************/

/**
 * 선택한 노출 방식에 따라 소개 이미지 또는 소개글과 목회자 이미지를 표시한다.
 * 데이터 조회나 편집 상태 없이 전달받은 표시값만 렌더링한다.
 */
function PastorProfileView({
  isSingleImageMode,
  viewImageSrc,
  introduction,
  chiefName,
}: Readonly<{
  isSingleImageMode: boolean;
  viewImageSrc: string | null;
  introduction: string;
  chiefName?: string;
}>) {
  let imageAlt = "담임목사 이미지";
  if (chiefName) {
    imageAlt = `담임목사 ${chiefName}`;
  }

  return (
    <>
      {isSingleImageMode && (
        <div className="rounded-none border border-slate-100 bg-slate-50/70 p-5 md:p-6">
          {viewImageSrc && (
            <img src={viewImageSrc} alt="목회자 소개 이미지" className="w-full h-auto max-h-[720px] rounded-none border border-slate-200 bg-white object-contain shadow-sm" />
          )}
          {!viewImageSrc && (
            <div className="w-full min-h-56 rounded-none border border-dashed border-slate-300 bg-white text-slate-500 text-sm flex items-center justify-center">
              등록된 단일 소개 이미지가 없습니다.
            </div>
          )}
        </div>
      )}
      {!isSingleImageMode && (
        <div className="grid grid-cols-1 md:grid-cols-[1fr_240px] gap-6 items-start rounded-none border border-slate-100 bg-slate-50/70 p-5 md:p-6">
          <div className="space-y-3 text-sm text-gray-700 leading-relaxed">
            <EditorViewer value={introduction} emptyText="담임목사 소개문이 아직 등록되지 않았습니다." />
          </div>
          <div className="shrink-0 flex justify-center md:justify-end">
            {viewImageSrc && (
              <img src={viewImageSrc} alt={imageAlt} className="w-56 h-auto rounded-none border border-slate-200 bg-white object-cover shadow-sm" />
            )}
            {!viewImageSrc && (
              <div className="w-56 min-h-56 rounded-none border border-dashed border-slate-300 bg-white text-slate-500 text-sm flex items-center justify-center">
                등록된 목사 이미지가 없습니다.
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
}
