import { useRef, useState, type ReactNode } from "react";
import { ChevronLeft, ChevronRight, ImageOff } from "lucide-react";
import { cn } from "@/lib/utils";

type ImageGalleryProps = {
  images: readonly string[];
  label: string;
  children?: ReactNode;
};

export function ImageGallery({ images, label, children }: Readonly<ImageGalleryProps>) {
  const urls = [...new Set(images.map((url) => url.trim()).filter(Boolean))].slice(0, 5);
  const [selectedUrl, setSelectedUrl] = useState<string | null>(null);
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  const previewRef = useRef<HTMLDivElement>(null);
  const thumbnailRefs = useRef<(HTMLButtonElement | null)[]>([]);
  const selectedIndex = Math.max(0, urls.indexOf(selectedUrl ?? ""));
  const currentUrl = urls[selectedIndex];

  const selectImage = (index: number) => {
    setSelectedUrl(urls[index]);
    previewRef.current?.scrollIntoView({ block: "nearest", behavior: "smooth" });
  };

  const gallery = (
    <section
      aria-label={`${label} 사진 갤러리`}
      className="min-w-0 space-y-3"
    >
      <div
        ref={previewRef}
        className={cn(
          "relative overflow-hidden rounded-xl bg-slate-100 ring-1 ring-inset ring-slate-200",
          (!currentUrl || currentUrl === failedUrl) && "aspect-[4/3] max-h-[48dvh] w-full sm:aspect-video",
        )}
      >
        {currentUrl && currentUrl !== failedUrl ? (
          <img
            src={currentUrl}
            alt={`${label} 대표 이미지`}
            draggable={false}
            onError={() => setFailedUrl(currentUrl)}
            className="block h-auto max-h-[48dvh] w-auto max-w-full object-contain object-center sm:h-[48dvh]"
          />
        ) : (
          <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 text-slate-500">
            <ImageOff aria-hidden="true" className="h-10 w-10 text-slate-300" />
            <p role="status" className="text-sm">
              {currentUrl ? "이미지를 불러오지 못했습니다." : "등록된 사진이 없습니다."}
            </p>
            {currentUrl && (
              <button
                type="button"
                onClick={() => setFailedUrl(null)}
                className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary"
              >
                이미지 다시 불러오기
              </button>
            )}
          </div>
        )}
        {urls.length > 0 && (
          <span aria-live="polite" aria-atomic="true" className="absolute bottom-3 right-3 rounded-full bg-slate-900/70 px-3 py-1 text-xs tabular-nums text-white">
            {selectedIndex + 1} / {urls.length}
          </span>
        )}
        {urls.length > 1 && (
          <>
            <button
              type="button"
              aria-label="이전 사진"
              onClick={() => selectImage((selectedIndex - 1 + urls.length) % urls.length)}
              className="absolute left-3 top-1/2 flex h-10 w-10 -translate-y-1/2 items-center justify-center rounded-full bg-white/90 text-slate-700 shadow-sm hover:bg-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary"
            >
              <ChevronLeft aria-hidden="true" className="h-5 w-5" />
            </button>
            <button
              type="button"
              aria-label="다음 사진"
              onClick={() => selectImage((selectedIndex + 1) % urls.length)}
              className="absolute right-3 top-1/2 flex h-10 w-10 -translate-y-1/2 items-center justify-center rounded-full bg-white/90 text-slate-700 shadow-sm hover:bg-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary"
            >
              <ChevronRight aria-hidden="true" className="h-5 w-5" />
            </button>
          </>
        )}
      </div>
      {urls.length > 0 && (
        <div role="group" aria-label="사진 선택" className="grid w-0 min-w-full grid-cols-5 gap-2">
          {urls.map((url, index) => (
            <button
              key={url}
              ref={(element) => { thumbnailRefs.current[index] = element; }}
              type="button"
              aria-label={`${index + 1}번 사진 보기`}
              aria-pressed={selectedIndex === index}
              onClick={() => selectImage(index)}
              onKeyDown={(event) => {
                let nextIndex: number;
                if (event.key === "ArrowRight") nextIndex = (index + 1) % urls.length;
                else if (event.key === "ArrowLeft") nextIndex = (index - 1 + urls.length) % urls.length;
                else if (event.key === "Home") nextIndex = 0;
                else if (event.key === "End") nextIndex = urls.length - 1;
                else return;
                event.preventDefault();
                selectImage(nextIndex);
                thumbnailRefs.current[nextIndex]?.focus();
              }}
              className={cn(
                "aspect-[4/3] min-h-11 min-w-0 w-full overflow-hidden rounded-lg border-2 bg-slate-100 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary focus-visible:ring-offset-2",
                selectedIndex === index
                  ? "border-brand-primary ring-2 ring-brand-primary/20"
                  : "border-transparent opacity-70 hover:border-slate-300 hover:opacity-100",
              )}
            >
              <img src={url} alt="" draggable={false} loading="lazy" className="h-full w-full object-cover" />
            </button>
          ))}
        </div>
      )}
    </section>
  );

  return (
    <div
      className={cn(
        "mx-auto min-w-0 max-w-full space-y-6",
        currentUrl && currentUrl !== failedUrl ? "w-fit" : "w-full",
      )}
    >
      {gallery}
      {/* Keep detail text from widening the photo-sized layout. */}
      {children && <div className="w-0 min-w-full">{children}</div>}
    </div>
  );
}
