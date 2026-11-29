/**
 * File Name   : historyPageWrite
 * Description : 연혁 연도·사건 작성 및 편집 화면
 * -----------------------------------------------------------------------------
 * 화면 상태, 사용자 이벤트, 렌더링을 구분하고 각 연도·이미지 편집 책임을 하위 컴포넌트에 둔다.
 */

import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AsyncFeedback, Button, DetailPageShell, FormField } from "../../../common/ui";
import { useAuthPermission } from "../../../common/auth/authPermission";
import { attachmentApi } from "../../../common/attachment";
import { getApiErrorMessage } from "../../../common/api/apiError";
import { useHistoryContent } from "./historyHook";
import type {
  HistoryEditState,
  HistoryRequest,
  HistoryYearRequest,
} from "./historyModel";
import {
  DndContext,
  closestCorners,
  PointerSensor,
  useSensor,
  useSensors,
  type DragEndEvent,
} from "@dnd-kit/core";
import { CSS } from "@dnd-kit/utilities";
import { toHistoryEditState, validateHistoryRequiredFields } from "./historyModel";
import {
  SortableContext,
  useSortable,
  verticalListSortingStrategy,
  arrayMove,
} from "@dnd-kit/sortable";
import { GripVertical } from "lucide-react";
import {
  Accordion,
  AccordionItem,
  AccordionTrigger,
  AccordionContent,
} from "../../../common/ui/accordion";
import { Input } from "../../../common/ui/input";

type EditableHistoryYear = HistoryYearRequest & {
  editorKey: string;
};

type HistoryWriteState = Omit<HistoryEditState, "timeline"> & {
  timeline: EditableHistoryYear[];
};

const HISTORY_LIST_PATH = "/about/history";

/****************************************************************************************************
 * helper method (화면 전용 표시값과 편집 행 키 구성)
 ****************************************************************************************************/

/**
 * 첨부 ID는 공통 다운로드 경로로 바꾸고, 기존 이미지 경로는 그대로 사용한다.
 */
function resolveImageSrc(value: string): string {
  return /^\d+$/.test(value) ? attachmentApi.buildDownloadUrl(value) : value;
}

/**
 * 화면에서만 사용하는 정렬 키를 제거해 API 요청 계약에 맞는 연도 객체를 만든다.
 */
function toHistoryYearRequest(year: EditableHistoryYear): HistoryYearRequest {
  return {
    historyId: year.historyId,
    year: year.year,
    events: year.events,
  };
}

/****************************************************************************************************
 * image component method (사건 첨부 이미지 선택·삭제)
 ****************************************************************************************************/

/**
 * 사건 이미지의 기존 참조, 신규 업로드와 삭제 ID를 관리한다.
 */
function EventImageManager({
  images,
  onImagesChange,
  onDeleteFile,
}: Readonly<{
  images: string[];
  onImagesChange: (next: string[]) => void;
  onDeleteFile: (fileId: string | number) => void;
}>) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);

  /**
   * 선택한 이미지를 공통 첨부 API로 업로드하고 성공한 참조를 편집 상태에 추가한다.
   */
  const handleFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) return;
    setUploading(true);
    setUploadError(null);
    const uploaded: string[] = [];

    try {
      for (const file of Array.from(files)) {
        const meta = await attachmentApi.upload(
          file,
          "history",
          "history-temp",
          "attachment",
        );
        uploaded.push(String(meta.fileId));
      }
    } catch (uploadFailure) {
      setUploadError(
        getApiErrorMessage(uploadFailure, "연혁 이미지 업로드에 실패했습니다."),
      );
    } finally {
      if (uploaded.length > 0) {
        onImagesChange([...images, ...uploaded]);
      }
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = "";
    }
  };

  return (
    <div className="space-y-2">
      <div className="flex flex-wrap gap-2">
        {images.map((src, index) => (
          <div key={`${src}-${index}`} className="relative">
            <img
              src={resolveImageSrc(src)}
              alt={`연혁 이미지 ${index + 1}`}
              className="h-20 w-28 border border-slate-200 bg-slate-100 object-cover"
            />
            <button
              type="button"
              onClick={() => {
                onImagesChange(images.filter((_, i) => i !== index));
                if (/^\d+$/.test(src)) onDeleteFile(src);
              }}
              className="absolute -right-2 -top-2 flex h-5 w-5 items-center justify-center rounded-full bg-red-500 text-xs font-bold text-white"
              aria-label="이미지 삭제"
            >
              ×
            </button>
          </div>
        ))}
      </div>
      {uploadError && (
        <p role="alert" className="text-xs text-red-600">
          {uploadError}
        </p>
      )}
      <input
        ref={fileInputRef}
        type="file"
        accept=".jpg,.jpeg,.png,.gif,.webp"
        multiple
        className="hidden"
        onChange={(e) => handleFiles(e.target.files)}
      />
      <button
        type="button"
        onClick={() => fileInputRef.current?.click()}
        disabled={uploading}
        className="rounded-none border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
      >
        {uploading ? "업로드 중..." : "+ 이미지 추가"}
      </button>
    </div>
  );
}

/****************************************************************************************************
 * year component method (연도별 사건 편집)
 ****************************************************************************************************/

/**
 * 연도 입력, 사건 목록 편집과 연도 단위 순서 이동을 제공한다.
 * 사건 상세의 펼침 버튼·연도 입력·삭제·드래그 버튼을 각각 분리해 중첩 버튼을 피한다.
 */
function HistoryYearEditor({
  year,
  index,
  sortableId,
  yearError,
  onYearChange,
  onRemove,
  onDeleteFile,
}: Readonly<{
  year: HistoryYearRequest;
  index: number;
  sortableId: string;
  yearError?: string;
  onYearChange: (next: HistoryYearRequest) => void;
  onRemove: () => void;
  onDeleteFile: (fileId: string | number) => void;
}>) {
  const {
    attributes,
    listeners,
    setActivatorNodeRef,
    setNodeRef,
    transform,
    transition,
    isDragging,
  } = useSortable({ id: sortableId });

  return (
    <div
      ref={setNodeRef}
      style={{
        transform: CSS.Transform.toString(transform),
        transition,
      }}
      className={`space-y-3 border border-slate-200 bg-slate-50/50 p-4 ${
        isDragging ? "relative z-10 opacity-70 shadow-md" : ""
      }`}
    >
      <Accordion type="single" collapsible className="w-full">
        <AccordionItem value={`year-${index}`}>
          <div className="flex flex-wrap items-center gap-2">
            <button
              ref={setActivatorNodeRef}
              type="button"
              {...attributes}
              {...listeners}
              aria-label={`연도 ${index + 1} 순서 이동`}
              className="flex h-9 w-8 shrink-0 cursor-grab items-center justify-center text-slate-400 active:cursor-grabbing"
            >
              <GripVertical aria-hidden="true" className="h-4 w-4" />
            </button>
            <AccordionTrigger className="w-auto justify-start py-1 text-left">
              <span className="text-sm font-bold text-brand-primary">
                연도 {index + 1}
              </span>
            </AccordionTrigger>
            <div className="w-full max-w-xs md:w-52">
              <FormField label={`연도 ${index + 1}`} required error={yearError}>
                {(controlProps) => (
                  <Input
                    {...controlProps}
                    value={year.year}
                    onChange={(e) => onYearChange({ ...year, year: e.target.value })}
                    placeholder="연도 (예: 2026년)"
                    className="w-full border border-slate-300 px-2 py-1.5 text-sm"
                  />
                )}
              </FormField>
            </div>
            <button
              type="button"
              onClick={onRemove}
              className="ml-auto shrink-0 text-xs font-semibold text-red-600 hover:underline"
            >
              연도 삭제
            </button>
          </div>
          <AccordionContent className="pt-2">
            <div className="space-y-2">
              {year.events.map((event, eventIndex) => (
                <div
                  key={event.eventId ?? `new-event-${eventIndex}`}
                  className="rounded-md border border-slate-200 bg-white p-3"
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-slate-500">
                      이벤트 {eventIndex + 1}
                    </span>
                    <button
                      type="button"
                      onClick={() =>
                        onYearChange({
                          ...year,
                          events: year.events.filter(
                            (_, i) => i !== eventIndex,
                          ),
                        })
                      }
                      className="text-xs font-semibold text-red-600 hover:underline"
                    >
                      이벤트 삭제
                    </button>
                  </div>
                  <div className="mt-2 grid grid-cols-1 gap-3 md:grid-cols-[140px_minmax(0,1fr)]">
                    <input
                      type="text"
                      aria-label={`사건 ${eventIndex + 1} 날짜`}
                      value={event.date}
                      onChange={(e) =>
                        onYearChange({
                          ...year,
                          events: year.events.map((item, i) =>
                            i === eventIndex
                              ? { ...item, date: e.target.value }
                              : item,
                          ),
                        })
                      }
                      placeholder="날짜 (예: 03.10)"
                      className="border border-slate-300 px-2 py-1.5 text-sm"
                    />
                    <input
                      type="text"
                      aria-label={`사건 ${eventIndex + 1} 내용`}
                      value={event.description}
                      onChange={(e) =>
                        onYearChange({
                          ...year,
                          events: year.events.map((item, i) =>
                            i === eventIndex
                              ? { ...item, description: e.target.value }
                              : item,
                          ),
                        })
                      }
                      placeholder="이벤트 내용"
                      className="border border-slate-300 px-2 py-1.5 text-sm"
                    />
                  </div>
                  <div className="mt-3">
                    <EventImageManager
                      images={event.images ?? []}
                      onImagesChange={(images) =>
                        onYearChange({
                          ...year,
                          events: year.events.map((item, i) =>
                            i === eventIndex ? { ...item, images } : item,
                          ),
                        })
                      }
                      onDeleteFile={onDeleteFile}
                    />
                  </div>
                </div>
              ))}
              <button
                type="button"
                onClick={() =>
                  onYearChange({
                    ...year,
                    events: [
                      ...year.events,
                      { date: "", description: "", images: [] },
                    ],
                  })
                }
                className="rounded-none border border-dashed border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-600 hover:bg-white"
              >
                + 이벤트 추가
              </button>
            </div>
          </AccordionContent>
        </AccordionItem>
      </Accordion>
    </div>
  );
}

export default function HistoryPageWrite() {
  const navigate = useNavigate();
  const {
    historyContent,
    loading,
    isHistoryReady,
    hasHistorySnapshot,
    loadError,
    error,
    successMessage,
    loadHistoryContent,
    saveHistoryContent,
    removeHistoryContent,
  } = useHistoryContent();
  const { hasAction } = useAuthPermission("PROGRAM_HOME");
  const canEdit = hasAction("edit");
  const canDelete = hasAction("delete");
  const loadFeedbackError =
    loadError ?? (!isHistoryReady ? error : null);
  const [editState, setEditState] = useState<HistoryWriteState>({
    timeline: [],
    deletedFileIds: [],
  });
  const [hasValidated, setHasValidated] = useState(false);
  const yearErrors = hasValidated ? validateHistoryRequiredFields(editState).timeline : [];
  const hasYearErrors = yearErrors.some((fields) => Boolean(fields.year));
  const nextEditorKey = useRef(0);

  /**************************************************************************************************
   * initial/lifecycle method (조회 및 서버값과 편집 상태 동기화)
   **************************************************************************************************/

  // 편집 전 서버 데이터를 먼저 확인하고, 실패 시 저장 대신 재시도를 제공한다.
  useEffect(() => {
    void loadHistoryContent();
  }, [loadHistoryContent]);

  // 서버 식별자와 화면 전용 키를 분리해 새 연도도 안정적인 React/DnD 키를 갖게 한다.
  const createEditorKey = useCallback(() => {
    nextEditorKey.current += 1;
    return `draft-year-${nextEditorKey.current}`;
  }, []);

  const toWriteState = useCallback(
    (content: typeof historyContent): HistoryWriteState => {
      const editState = toHistoryEditState(content);
      return {
        ...editState,
        timeline: editState.timeline.map((year) => ({
          ...year,
          editorKey:
            year.historyId == null
              ? createEditorKey()
              : `history-year-${year.historyId}`,
        })),
      };
    },
    [createEditorKey],
  );

  useEffect(() => {
    setEditState(toWriteState(historyContent));
    setHasValidated(false);
  }, [historyContent, toWriteState]);

  /**************************************************************************************************
   * event method (연도·사건 편집 및 저장·삭제)
   **************************************************************************************************/

  // 포인터 이동이 조금 발생한 뒤에만 드래그 정렬을 시작해 일반 클릭과 구분한다.
  const dndSensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 8 } }),
  );

  const updateYear = (index: number, next: HistoryYearRequest) => {
    setEditState((prev) => ({
      ...prev,
      timeline: prev.timeline.map((item, i) =>
        i === index ? { ...next, editorKey: item.editorKey } : item,
      ),
    }));
  };

  const buildRequest = (): HistoryRequest => ({
    timeline: editState.timeline.map(toHistoryYearRequest),
    deletedFileIds: editState.deletedFileIds,
  });

  const handleYearDragEnd = ({ active, over }: DragEndEvent) => {
    if (!over || active.id === over.id) return;

    setEditState((prev) => {
      const oldIndex = prev.timeline.findIndex(
        (year) => year.editorKey === String(active.id),
      );
      const newIndex = prev.timeline.findIndex(
        (year) => year.editorKey === String(over.id),
      );
      if (oldIndex < 0 || newIndex < 0) return prev;

      return {
        ...prev,
        timeline: arrayMove(prev.timeline, oldIndex, newIndex),
      };
    });
  };

  const handleYearAdd = () => {
    setEditState((prev) => ({
      ...prev,
      timeline: [
        ...prev.timeline,
        { year: "", events: [], editorKey: createEditorKey() },
      ],
    }));
  };

  const handleYearRemove = (index: number) => {
    setEditState((prev) => ({
      ...prev,
      timeline: prev.timeline.filter((_, itemIndex) => itemIndex !== index),
    }));
  };

  const handleFileDelete = (fileId: string | number) => {
    setEditState((prev) => ({
      ...prev,
      deletedFileIds: prev.deletedFileIds.includes(fileId)
        ? prev.deletedFileIds
        : [...prev.deletedFileIds, fileId],
    }));
  };

  /**
   * 연도 입력을 검증한 뒤 기존 요청 형식으로 저장하고 성공하면 조회 화면으로 이동한다.
   */
  const handleSave = async () => {
    if (!isHistoryReady || loading) return;
    const request = buildRequest();
    setHasValidated(true);
    if (validateHistoryRequiredFields(request).timeline.some((fields) => fields.year)) return;
    try {
      await saveHistoryContent(request);
      navigate(HISTORY_LIST_PATH);
    } catch {
      // 저장 오류는 useHistoryContent.error로 표시하고 편집 상태는 유지한다.
    }
  };

  /**
   * 연혁 전체 삭제를 확인받고, 서버 삭제가 성공한 경우 조회 화면으로 이동한다.
   */
  const handleDelete = async () => {
    if (!isHistoryReady || loading) return;
    if (!window.confirm("연혁 정보를 모두 삭제하시겠습니까?")) return;
    try {
      await removeHistoryContent();
      navigate(HISTORY_LIST_PATH);
    } catch {
      // 삭제 오류는 useHistoryContent.error로 표시한다.
    }
  };

  /**************************************************************************************************
   * render method (조회 피드백, 정렬 가능한 연혁 편집기 및 작업 버튼)
   **************************************************************************************************/

  return (
    <DetailPageShell
      titleSuffix="작성"
      actions={
        <Button variant="outline" onClick={() => navigate(HISTORY_LIST_PATH)}>
          목록
        </Button>
      }
    >
      {loadFeedbackError ? (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-3 border border-red-100 bg-red-50 px-3 py-2 text-sm text-red-700"
        >
          <p>{loadFeedbackError}</p>
          {!isHistoryReady && (
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                void loadHistoryContent();
              }}
              disabled={loading}
            >
              다시 불러오기
            </Button>
          )}
        </div>
      ) : (
        <AsyncFeedback
          loading={loading && !isHistoryReady}
          loadingMessage="연혁 정보를 불러오는 중..."
        />
      )}
      {isHistoryReady && (error || successMessage) && (
        <div
          role={error ? "alert" : "status"}
          className={`border px-3 py-2 text-sm ${
            error
              ? "border-red-100 bg-red-50 text-red-700"
              : "border-green-100 bg-green-50 text-green-700"
          }`}
        >
          {error ?? successMessage}
        </div>
      )}
      {isHistoryReady && hasYearErrors && (
        <div role="alert" className="border border-red-100 bg-red-50 px-3 py-2 text-sm text-red-700">
          연도 입력값을 확인해 주세요.
        </div>
      )}

      {(isHistoryReady || hasHistorySnapshot) && (
        <>
          <DndContext
            sensors={dndSensors}
            collisionDetection={closestCorners}
            onDragEnd={handleYearDragEnd}
          >
            <SortableContext
              items={editState.timeline.map((year) => year.editorKey)}
              strategy={verticalListSortingStrategy}
            >
              <div className="space-y-3">
                {editState.timeline.map((year, index) => (
                  <HistoryYearEditor
                    key={year.editorKey}
                    year={year}
                    index={index}
                    sortableId={year.editorKey}
                    yearError={yearErrors[index]?.year}
                    onYearChange={(next) => updateYear(index, next)}
                    onRemove={() => handleYearRemove(index)}
                    onDeleteFile={handleFileDelete}
                  />
                ))}
                <button
                  type="button"
                  onClick={handleYearAdd}
                  className="rounded-none border border-dashed border-slate-300 px-4 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-50"
                >
                  + 연도 추가
                </button>
              </div>
            </SortableContext>
          </DndContext>
        </>
      )}

      <div className="flex items-center gap-2 border-t border-slate-200 pt-4">
        <Button
          onClick={handleSave}
          disabled={loading || !isHistoryReady || !canEdit}
        >
          저장
        </Button>
        <Button
          variant="outline"
          onClick={() => navigate(HISTORY_LIST_PATH)}
        >
          취소
        </Button>
        {canDelete && (
          <Button
            variant="destructive"
            onClick={handleDelete}
            disabled={loading || !isHistoryReady}
          >
            전체 삭제
          </Button>
        )}
      </div>
    </DetailPageShell>
  );
}
