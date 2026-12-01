import {
  Fragment,
  useEffect,
  useRef,
  useState,
  type KeyboardEvent as ReactKeyboardEvent,
  type MouseEvent as ReactMouseEvent,
  type PointerEvent as ReactPointerEvent,
  type SyntheticEvent as ReactSyntheticEvent,
} from "react";
import { Link, useNavigate } from "react-router-dom";
import {
  Award,
  BookOpen,
  Calendar,
  ChevronLeft,
  ChevronRight,
  ClipboardList,
  Clock,
  Droplets,
  Flower2,
  HandHeart,
  Heart,
  Image as ImageIcon,
  MapPin,
  Moon,
  MoonStar,
  Play,
  Tv,
  UserPlus,
  X,
  type LucideIcon,
} from "lucide-react";
import { useOfficialIndexData } from "./officialIndexHook";
import OfficialIndexPopup from "./officialIndexPopup";
import LiveBanner from "../worship/live/LiveBanner";
import { liveApi } from "../worship/live/liveApi";
import { parseLiveSermonTitle } from "../worship/live/liveModel";
import { memberNewsApi } from "../news/member/memberApi";
import { MEMBER_EVENT_TYPE_OPTIONS } from "../news/member/memberModel";

const QUICK_MENUS: { to: string; icon: LucideIcon; label: string }[] = [
  { to: "/worship/sermons", icon: Tv, label: "주일설교" },
  { to: "/news/nextsteps", icon: UserPlus, label: "새가족등록" },
  { to: "/news/bulletin", icon: BookOpen, label: "주보" },
  { to: "/about/contribution", icon: Heart, label: "온라인헌금" },
  { to: "/worship/time", icon: Calendar, label: "예배시간" },
  { to: "/about/location", icon: MapPin, label: "오시는 길" },
];

const WORSHIP_SCHEDULE: { day: string; title: string; time: string }[] = [
  { day: "매일", title: "새벽예배", time: "오전 5:00" },
  { day: "주일", title: "주일낮예배", time: "오전 11:00" },
  { day: "주일", title: "주일저녁예배", time: "오후 7:00" },
  { day: "수요", title: "수요예배", time: "오후 7:30" },
  { day: "금요", title: "금요심야예배", time: "오후 9:30" },
];

const GF = [
  "/img/gallery1.svg",
  "/img/gallery2.svg",
  "/img/gallery3.svg",
  "/img/church-bg.svg",
];

type SermonTabKey = "sunday" | "sunday_evening" | "wednesday" | "friday";

const SERMON_TABS: {
  key: SermonTabKey;
  label: string;
  icon: LucideIcon;
  category?: string;
}[] = [
  {
    key: "sunday",
    label: "주일낮예배",
    icon: Tv,
    category: "sunday_day",
  },
  {
    key: "sunday_evening",
    label: "주일저녁예배",
    icon: MoonStar,
    category: "sunday_evening",
  },
  {
    key: "wednesday",
    label: "수요예배",
    icon: Calendar,
    category: "wednesday",
  },
  {
    key: "friday",
    label: "금요심야기도회",
    icon: Moon,
    category: "friday",
  },
];

type SermonMeta = {
  date: string;
  title: string;
  scripture: string;
  preacher: string;
  linkUrl: string;
  thumbnailUrl: string;
};

const EMPTY_SERMON_META: SermonMeta = {
  date: "",
  title: "",
  scripture: "",
  preacher: "",
  linkUrl: "",
  thumbnailUrl: "",
};

function resolveImageUrl(rawUrl: unknown, fallbackUrl: string): string {
  if (!rawUrl || typeof rawUrl !== "string") return fallbackUrl;
  if (rawUrl.startsWith("http") || rawUrl.startsWith("/")) return rawUrl;
  return `/api/common/files/${rawUrl}/download`;
}
function toSafeText(value: unknown): string {
  if (value == null) return "";
  if (typeof value !== "string" && typeof value !== "number") return "";
  return String(value);
}
function toEmbedUrl(url: string): string {
  const matched = url.match(
    /(?:youtube\.com\/(?:watch\?v=|live\/|embed\/)|youtu\.be\/)([\w-]{6,})/,
  );
  if (!matched) return url;
  return `https://www.youtube.com/embed/${matched[1]}?autoplay=1`;
}
function firstImageSource(html: unknown): string {
  if (!html || typeof html !== "string") return "";
  const imageSourcePattern = /<img[^>]+src=["']([^"']+)["']/i;
  const matched = imageSourcePattern.exec(html);
  return matched ? matched[1] : "";
}

/* ============================================================
   SermonTabSection — 방송설교 세그먼트 탭 섹션
   - 상단 세그먼트 컨트롤 4개(주일낮예배 | 주일저녁예배 | 수요예배 | 금요심야기도회)
   - 하단 메인 영상에 최신 설교 썸네일과 정보를 표시하고 클릭 시 모달 재생
   - 주일/수요/금요 최신 영상 1개씩 조회 → 제목을 '/' 기준으로 분리하여 표시
   ============================================================ */
function SermonTabSection() {
  const [tab, setTab] = useState<SermonTabKey>("sunday");
  const [playerUrl, setPlayerUrl] = useState<string | null>(null);
  const sermonTabButtons = useRef<Array<HTMLButtonElement | null>>([]);
  const [sermonMeta, setSermonMeta] = useState<
    Record<SermonTabKey, SermonMeta>
  >({
    sunday: EMPTY_SERMON_META,
    sunday_evening: EMPTY_SERMON_META,
    wednesday: EMPTY_SERMON_META,
    friday: EMPTY_SERMON_META,
  });

  const activeTab =
    SERMON_TABS.find(function (sermonTab) {
      return sermonTab.key === tab;
    }) ?? SERMON_TABS[0];

  // 각 예배의 최신 영상 정보와 제목 메타데이터를 함께 표시한다.
  useEffect(function () {
    let cancelled = false;

    SERMON_TABS.forEach(function (sermonTab) {
      if (!sermonTab.category) return;
      liveApi
        .getLiveItems(sermonTab.category)
        .then(function (items) {
          if (cancelled) return;
          const latestItem = items && items[0] ? items[0] : null;
          if (latestItem) {
            setSermonMeta(function (previousMeta) {
              return {
                ...previousMeta,
                [sermonTab.key]: {
                  ...parseLiveSermonTitle(latestItem.title),
                  linkUrl: latestItem.linkUrl ?? "",
                  thumbnailUrl: resolveImageUrl(latestItem.thumbnailUrl, ""),
                },
              };
            });
          }
        })
        .catch(function () {
          // 조회에 실패하면 해당 카테고리의 기본 배경과 안내를 표시한다.
        });
    });

    return function () {
      cancelled = true;
    };
  }, []);

  const activeMeta = sermonMeta[activeTab.key];

  // 메인 영상 공통 스타일 (세그먼트 컨트롤 하단, 16:9)
  const mainBoxClassName =
    "group relative block aspect-video w-full overflow-hidden rounded-xl border border-slate-200 text-left";

  function handleSermonTabKeyDown(
    event: ReactKeyboardEvent<HTMLButtonElement>,
    index: number,
  ) {
    let nextIndex: number | undefined;
    if (event.key === "ArrowRight") {
      nextIndex = (index + 1) % SERMON_TABS.length;
    } else if (event.key === "ArrowLeft") {
      nextIndex = (index - 1 + SERMON_TABS.length) % SERMON_TABS.length;
    } else if (event.key === "Home") {
      nextIndex = 0;
    } else if (event.key === "End") {
      nextIndex = SERMON_TABS.length - 1;
    }

    if (nextIndex !== undefined) {
      event.preventDefault();
      setTab(SERMON_TABS[nextIndex].key);
      sermonTabButtons.current[nextIndex]?.focus();
    }
  }

  // 썸네일 로딩 실패 시 깨진 이미지 대신 배경색만 남긴다.
  function handleThumbnailError(event: ReactSyntheticEvent<HTMLImageElement>) {
    event.currentTarget.style.display = "none";
  }

  // 모달 내부 클릭이 배경 클릭으로 처리되지 않도록 전파를 막는다.
  function handleModalContentClick(event: ReactMouseEvent<HTMLDivElement>) {
    event.stopPropagation();
  }

  function handlePlayerOpen() {
    if (activeMeta.linkUrl) setPlayerUrl(toEmbedUrl(activeMeta.linkUrl));
  }

  function handlePlayerClose() {
    setPlayerUrl(null);
  }

  // 썸네일 위에 대비가 확보되는 하단 정보 영역을 겹쳐 표시한다.
  const overlayContent = (
    <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/85 via-black/55 to-transparent px-4 pb-4 pt-16 text-left text-white sm:px-6 sm:pb-6 sm:pt-24">
      <p className="text-[10px] font-semibold tracking-wide text-white/75 sm:text-xs">
        {activeTab.label}
      </p>
      {activeMeta.title ? (
        <p className="mt-1 line-clamp-2 text-lg font-bold leading-snug sm:text-2xl">
          {activeMeta.title}
        </p>
      ) : (
        <p className="mt-1 text-sm font-medium text-white/90 sm:text-base">
          최신 설교 영상을 확인해 보세요
        </p>
      )}
      {(activeMeta.scripture || activeMeta.preacher || activeMeta.date) && (
        <p className="mt-2 line-clamp-1 text-[10px] text-white/80 sm:text-sm">
          {[activeMeta.scripture, activeMeta.preacher, activeMeta.date]
            .filter(Boolean)
            .join(" · ")}
        </p>
      )}
    </div>
  );

  const ActiveIcon = activeTab.icon;
  const mainBoxContent = (
    <>
      <div className="absolute inset-0 bg-gradient-to-br from-slate-800 via-slate-700 to-brand-dark" />
      <ActiveIcon className="absolute left-1/2 top-1/2 h-16 w-16 -translate-x-1/2 -translate-y-1/2 text-white/20" />
      {activeMeta.thumbnailUrl && (
        <img src={activeMeta.thumbnailUrl} alt="" className="absolute inset-0 h-full w-full object-cover" onError={handleThumbnailError} />
      )}
      {overlayContent}
      {activeMeta.linkUrl && (
        <span className="absolute inset-0 flex items-center justify-center">
          <span className="flex h-14 w-14 items-center justify-center rounded-full bg-white/90 text-slate-900 shadow-lg transition-transform group-hover:scale-105 sm:h-16 sm:w-16">
            <Play className="h-7 w-7 translate-x-0.5" fill="currentColor" />
          </span>
        </span>
      )}
    </>
  );

  return (
    <div className="flex w-full min-w-0 flex-col gap-4">
      {/* 세그먼트 컨트롤 탭 (PC·모바일 공통 상단 배치) */}
      <div className="-mx-2 overflow-x-auto px-2 sm:mx-0 sm:px-0">
        <div className="flex min-w-max gap-1 rounded-lg bg-slate-100 p-1 sm:w-full" role="tablist" aria-label="예배 영상 종류">
          {SERMON_TABS.map(function (sermonTab, index) {
            const isSelected = tab === sermonTab.key;
            const Icon = sermonTab.icon;
            const tabClassName = `flex shrink-0 items-center justify-center gap-1.5 rounded-md px-3 py-2 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-primary sm:flex-1 sm:px-2 sm:text-sm ${isSelected ? "bg-white text-brand-primary shadow-sm" : "text-slate-500 hover:text-brand-dark"}`;
            return (
              <button key={sermonTab.key} id={`homepage-sermon-tab-${sermonTab.key}`} ref={(node) => { sermonTabButtons.current[index] = node; }} type="button" role="tab" aria-selected={isSelected} aria-controls="homepage-sermon-panel" tabIndex={isSelected ? 0 : -1} onClick={() => setTab(sermonTab.key)} onKeyDown={(event) => handleSermonTabKeyDown(event, index)} className={tabClassName}>
                <Icon className="hidden h-4 w-4 sm:block" />
                <span className="whitespace-nowrap">{sermonTab.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* 큰 메인 영상 — 클릭 시 모달 플레이어(라이트박스)로 재생 */}
      <div id="homepage-sermon-panel" role="tabpanel" aria-labelledby={`homepage-sermon-tab-${tab}`} tabIndex={0} className="relative min-w-0 outline-none">
        {activeMeta.linkUrl ? (
          <button type="button" onClick={handlePlayerOpen} className={mainBoxClassName} aria-label={`${activeMeta.title || activeTab.label} 영상 재생`}>
            {mainBoxContent}
          </button>
        ) : (
          <div className={mainBoxClassName}>{mainBoxContent}</div>
        )}
      </div>

      {/* 유튜브 모달 플레이어 (라이트박스) */}
      {playerUrl && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4" onClick={handlePlayerClose} role="dialog" aria-modal="true" aria-label="설교 영상 플레이어">
          <div className="relative w-full max-w-4xl bg-black shadow-2xl" onClick={handleModalContentClick}>
            <button type="button" onClick={handlePlayerClose} className="absolute -top-10 right-0 flex h-8 w-8 items-center justify-center rounded-full bg-white/10 text-white hover:bg-white/20" aria-label="닫기" >
              <X className="h-4 w-4" />
            </button>
            <div className="aspect-video w-full">
              <iframe src={playerUrl} title="설교 영상" className="h-full w-full" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowFullScreen />
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

/* ============================================================
   NewBelieverSection — 새가족 안내 6단계 프로세스 섹션
   - PC·모바일 동일: 가로 6단계 프로세스(아이콘 + 하단 텍스트 + 화살표)
   - 모바일: 가로 스크롤이 발생하는 폭 미만이면 3개씩 2줄로 전환(줄 내부 화살표 유지)
   - 섹션 진입 시 단계별 순차 페이드인(스태거 160ms)
   ============================================================ */
const NEW_BELIEVER_STEPS: { icon: LucideIcon; title: string }[] = [
  { icon: ClipboardList, title: "새가족등록" },
  { icon: Flower2, title: "환영·영접" },
  { icon: HandHeart, title: "1:1 섬김이" },
  { icon: Award, title: "새가족수료" },
  { icon: BookOpen, title: "양육훈련" },
  { icon: Droplets, title: "세례식" },
];

const STEP_COUNT = NEW_BELIEVER_STEPS.length;

function NewBelieverSection() {
  const rootRef = useRef<HTMLDivElement>(null);
  const [visibleCount, setVisibleCount] = useState(0);
  const [isWrapped, setIsWrapped] = useState(false);
  const naturalWidthRef = useRef(0);
  const wrappedRef = useRef(false);

  useEffect(function () {
    const element = rootRef.current;
    if (!element) return;
    if (typeof IntersectionObserver === "undefined") {
      setVisibleCount(STEP_COUNT);
      return;
    }
    let cancelled = false;
    const observer = new IntersectionObserver(
      function (entries) {
        if (
          entries.some(function (entry) {
            return entry.isIntersecting;
          })
        ) {
          NEW_BELIEVER_STEPS.forEach(function (_, stepIndex) {
            window.setTimeout(function () {
              if (!cancelled) {
                setVisibleCount(function (previousCount) {
                  return Math.max(previousCount, stepIndex + 1);
                });
              }
            }, 160 * stepIndex);
          });
          observer.disconnect();
        }
      },
      { threshold: 0.15 },
    );
    observer.observe(element);
    return function () {
      cancelled = true;
      observer.disconnect();
    };
  }, []);

  // 가로 스크롤 발생 기준 감지: 한 줄 폭이 컨테이너 폭을 넘어서면 3x2 그리드로 전환
  useEffect(function () {
    const element = rootRef.current;
    if (!element) return;
    const measure = function () {
      if (wrappedRef.current) {
        const isWrappedNow = element.clientWidth + 1 < naturalWidthRef.current;
        wrappedRef.current = isWrappedNow;
        setIsWrapped(isWrappedNow);
      } else {
        naturalWidthRef.current = element.scrollWidth;
        const isWrappedNow = element.scrollWidth > element.clientWidth + 1;
        wrappedRef.current = isWrappedNow;
        setIsWrapped(isWrappedNow);
      }
    };
    measure();
    const resizeObserver = new ResizeObserver(measure);
    resizeObserver.observe(element);
    return function () {
      resizeObserver.disconnect();
    };
  }, []);

  function getStepClassName(stepIndex: number): string {
    return `transition-all duration-500 ${stepIndex < visibleCount ? "translate-y-0 opacity-100" : "translate-y-2 opacity-0"}`;
  }

  return (
    <section className="bg-slate-50 py-12">
      <div className="container mx-auto px-6">
        <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-[minmax(280px,360px)_1fr]">
          {/* 좌측 안내 */}
          <div className="space-y-4 text-center lg:text-left">
            <h2 className="text-2xl font-bold text-brand-dark">
              처음오셨나요?
            </h2>
            <p className="text-sm leading-relaxed text-gray-500">
              새가족 여러분을 주님의 이름으로 환영합니다. 첫 방문부터 새가족
              등록까지 다사랑교회가 자세히 안내해 드립니다.
            </p>
            <Link to="/news/nextsteps" className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-brand-primary px-6 py-3 text-sm font-semibold text-white transition-colors hover:bg-[#4e5caf] lg:w-auto">
              새가족 안내 자세히 보기 <ChevronRight className="h-4 w-4" />
            </Link>
          </div>

          {/* 가로 6단계 프로세스 (PC·모바일 동일, 좁은 모바일은 3개씩 2줄 + 줄 내부 화살표) */}
          <div ref={rootRef} className={isWrapped ? "grid grid-cols-[1fr_auto_1fr_auto_1fr] items-stretch gap-2" : "flex items-stretch gap-1 overflow-x-auto pb-2 lg:gap-0"}>
            {NEW_BELIEVER_STEPS.map(function (step, stepIndex) {
              const Icon = step.icon;
              const isLast = stepIndex === STEP_COUNT - 1;
              const showArrow = isWrapped ? stepIndex % 3 !== 2 : !isLast;
              const stepItemClassName = `flex flex-col items-center gap-2 text-center ${isWrapped ? "" : "min-w-[78px] flex-1 "}${getStepClassName(stepIndex)}`;
              return (
                <Fragment key={step.title}>
                  <div className={stepItemClassName}>
                    <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full border-2 border-brand-primary/30 bg-white text-brand-primary lg:h-14 lg:w-14">
                      <Icon className="h-5 w-5 lg:h-6 lg:w-6" />
                    </div>
                    <p className="text-xs font-bold text-brand-dark lg:text-sm">
                      {step.title}
                    </p>
                  </div>
                  {showArrow && (
                    <ChevronRight className="h-8 w-8 shrink-0 self-center text-slate-300 lg:h-10 lg:w-10" />
                  )}
                </Fragment>
              );
            })}
          </div>
        </div>
      </div>
    </section>
  );
}

/* ============================================================
   ChurchNewsCarousel — 공지사항 카드 그리드
   - 이미지(있을 경우) 상단 + 제목/날짜 하단 카드 형태
   - PC 최대 4개 / 모바일 최대 2개 노출
   - 3일 이내 게시글은 NEW 태그 표시
   ============================================================ */
interface ChurchNewsItem {
  id: string;
  title: string;
  date: string;
  imageUrl?: string;
}

type MemberNewsItem = {
  articleId: number;
  title: string;
  metadata: Record<string, unknown> | string;
  createdAt: string;
};

const MEMBER_EVENT_LABELS = Object.fromEntries(
  MEMBER_EVENT_TYPE_OPTIONS.map(function (option) {
    return [option.value, option.label];
  }),
);

function getMemberNewsMetadata(
  metadata: MemberNewsItem["metadata"],
): Record<string, unknown> {
  if (typeof metadata === "string") {
    try {
      const parsed: unknown = JSON.parse(metadata);
      return parsed && typeof parsed === "object"
        ? (parsed as Record<string, unknown>)
        : {};
    } catch {
      return {};
    }
  }
  return metadata ?? {};
}

function getMemberEventType(metadata: Record<string, unknown>): string {
  return typeof metadata.eventType === "string" ? metadata.eventType : "";
}

function formatMemberNewsDate(value: string): string {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value.slice(0, 10);
  return date.toLocaleDateString("ko-KR");
}

function MemberNewsWidget() {
  const [items, setItems] = useState<MemberNewsItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(
    function () {
      let cancelled = false;
      setLoading(true);
      setError(null);

      memberNewsApi
        .getList(0)
        .then(function (page) {
          if (!cancelled) {
            setItems((page.content ?? []).slice(0, 4) as MemberNewsItem[]);
          }
        })
        .catch(function (reason) {
          if (cancelled) return;
          setError(
            reason instanceof Error && reason.message.trim()
              ? reason.message
              : "성도소식을 불러오지 못했습니다.",
          );
        })
        .finally(function () {
          if (!cancelled) setLoading(false);
        });

      return function () {
        cancelled = true;
      };
    },
    [reloadKey],
  );

  const retry = function () {
    setReloadKey(function (key) {
      return key + 1;
    });
  };

  let content: JSX.Element;
  if (loading && items.length === 0) {
    content = (
      <p className="py-8 text-center text-sm text-gray-400">
        성도소식을 불러오는 중입니다.
      </p>
    );
  } else if (items.length === 0 && error) {
    content = (
      <div role="alert" className="flex flex-col items-center gap-3 py-6 text-center">
        <p className="text-sm text-rose-700">{error}</p>
        <button type="button" onClick={retry} className="text-sm font-semibold text-brand-primary underline underline-offset-2">
          다시 시도
        </button>
      </div>
    );
  } else if (items.length === 0) {
    content = (
      <p className="py-8 text-center text-sm text-gray-400">
        등록된 성도소식이 없습니다.
      </p>
    );
  } else {
    content = (
      <>
        {error && (
          <div role="alert" className="mb-2 flex items-center justify-between gap-3 rounded-md border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
            <span>{error}</span>
            <button type="button" onClick={retry} className="font-semibold underline underline-offset-2">
              다시 시도
            </button>
          </div>
        )}
        <ul className="divide-y divide-gray-100">
          {items.map(function (item) {
            const metadata = getMemberNewsMetadata(item.metadata);
            const eventType = getMemberEventType(metadata);
            const eventLabel = MEMBER_EVENT_LABELS[eventType] ?? "성도소식";

            return (
              <li key={item.articleId} className="py-3 first:pt-0 last:pb-0">
                <Link to={`/news/member/view?rqstNo=${item.articleId}`} className="group flex items-center gap-3">
                  <div className="flex min-w-0 flex-1 items-center gap-2">
                    <span className="shrink-0 rounded-full bg-brand-primary/10 px-2 py-1 text-[11px] font-bold text-brand-primary">
                      {eventLabel}
                    </span>
                    <p className="min-w-0 flex-1 truncate text-sm font-semibold text-gray-700 group-hover:text-brand-primary">
                      {item.title}
                    </p>
                  </div>
                  <span className="shrink-0 text-xs text-gray-400">
                    {formatMemberNewsDate(item.createdAt)}
                  </span>
                </Link>
              </li>
            );
          })}
        </ul>
      </>
    );
  }

  return (
    <div className="flex flex-col">
      <div className="flex items-center justify-between">
        <h3 className="flex items-center gap-2 text-lg font-bold text-brand-dark">
          <Heart className="h-4 w-4 text-brand-primary" /> 성도소식
        </h3>
        <Link to="/news/member" className="text-base font-bold text-brand-primary hover:underline">
          + 더보기
        </Link>
      </div>
      <div className="mt-3 flex-1 rounded-lg border border-slate-200 bg-white p-4">
        {content}
      </div>
    </div>
  );
}

function isNewDate(dateText: string): boolean {
  const parsedTime = Date.parse(dateText);
  if (Number.isNaN(parsedTime)) return false;
  return Date.now() - parsedTime < 3 * 86400000;
}

function ChurchNewsCarousel({ items }: Readonly<{ items: ChurchNewsItem[] }>) {
  const list = (items || []).slice(0, 4);

  return (
    <section className="bg-white py-14">
      <div className="container mx-auto space-y-8 px-6">
        <div className="relative space-y-2 text-center">
          <h2 className="text-2xl font-bold text-brand-dark lg:text-3xl">
            공지사항
          </h2>
          <p className="text-base text-gray-500">
            다사랑교회의 공지사항을 전합니다.
          </p>
          <Link to="/news/notice" className="absolute right-0 top-1 text-base font-bold text-brand-primary hover:underline">
            + 더보기
          </Link>
        </div>

        {list.length === 0 ? (
          <p className="py-10 text-center text-sm text-gray-400">
            등록된 공지사항이 없습니다.
          </p>
        ) : (
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4 lg:gap-6">
            {list.map(function (newsItem) {
              return (
                <Link key={newsItem.id || newsItem.title} to={newsItem.id ? `/news/notice/view?rqstNo=${newsItem.id}` : "/news/notice"} className="group overflow-hidden rounded-lg border border-slate-200 bg-white transition-all hover:border-brand-primary/40 hover:shadow-md">
                  <div className="relative aspect-[3/4] w-full overflow-hidden bg-slate-100">
                    {newsItem.imageUrl ? (
                      <img src={newsItem.imageUrl} alt={newsItem.title} loading="lazy" className="h-full w-full object-contain" />
                    ) : (
                      <div className="flex h-full w-full items-center justify-center text-slate-300">
                        <ImageIcon className="h-8 w-8" />
                      </div>
                    )}
                    {isNewDate(newsItem.date) && (
                      <span className="absolute left-2 top-2 rounded bg-red-500 px-1.5 py-0.5 text-[10px] font-bold text-white">
                        NEW
                      </span>
                    )}
                  </div>
                  <div className="p-4">
                    <p className="line-clamp-2 text-sm font-semibold text-brand-dark group-hover:text-brand-primary">
                      {newsItem.title}
                    </p>
                    <p className="mt-2 text-xs text-gray-400">{newsItem.date}</p>
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}

/* ============================================================
   GalleryAsymmetricGrid — 다사랑앨범 PC 비대칭 그리드 렌더러
   - PC(lg 이상): 좌측 대형 1장 + 우측 2x2 소형 4장 비대칭 그리드
   - 모바일: React 상태 기반 드래그 캐러셀(클릭 유지 후 좌우 이동 시 인덱스 갱신)
   ============================================================ */
interface GalleryGridItem {
  id: string | number;
  title: string;
  imageUrl?: string;
  date?: string;
}

interface GalleryAsymmetricGridProps {
  items: GalleryGridItem[];
  onItemClick?: (item: GalleryGridItem) => void;
  emptyText?: string;
}

function MobileGalleryCarousel({
  items,
  onItemClick,
}: Readonly<{
  items: GalleryGridItem[];
  onItemClick?: (item: GalleryGridItem) => void;
}>) {
  const viewRef = useRef<HTMLDivElement>(null);
  const [viewWidth, setViewWidth] = useState(0);
  const [index, setIndex] = useState(0);
  const [dragX, setDragX] = useState(0);
  const [isDragging, setIsDragging] = useState(false);
  const indexRef = useRef(0);
  const draggingRef = useRef(false);
  const movedRef = useRef(false);
  const startXRef = useRef(0);
  const dragXRef = useRef(0);
  const pressedIndexRef = useRef(-1);
  const itemCount = items.length;
  const cardWidth = viewWidth > 0 ? viewWidth * 0.78 + 12 : 300;
  const clampedIndex = Math.max(0, Math.min(index, itemCount - 1));
  indexRef.current = clampedIndex;
  const trackX = -clampedIndex * cardWidth + (isDragging ? dragX : 0);

  useEffect(function () {
    const element = viewRef.current;
    if (!element) return;
    const measure = function () {
      setViewWidth(element.clientWidth);
    };
    measure();
    const resizeObserver = new ResizeObserver(measure);
    resizeObserver.observe(element);
    return function () {
      resizeObserver.disconnect();
    };
  }, []);

  function handlePointerDown(event: ReactPointerEvent<HTMLDivElement>) {
    const pressedButton = (event.target as HTMLElement).closest("[data-slide-index]");
    const pressedIndex = pressedButton
      ? Number(pressedButton.getAttribute("data-slide-index"))
      : -1;
    pressedIndexRef.current = pressedIndex;
    draggingRef.current = true;
    movedRef.current = false;
    startXRef.current = event.clientX;
    dragXRef.current = 0;
    setIsDragging(true);
    setDragX(0);
    try {
      event.currentTarget.setPointerCapture(event.pointerId);
    } catch {
      /* noop */
    }
  }

  function handlePointerMove(event: ReactPointerEvent<HTMLDivElement>) {
    if (!draggingRef.current) return;
    const dragDistance = event.clientX - startXRef.current;
    dragXRef.current = dragDistance;
    if (Math.abs(dragDistance) > 5) movedRef.current = true;
    setDragX(dragDistance);
  }

  function handlePointerUp() {
    if (!draggingRef.current) return;
    draggingRef.current = false;
    const dragDistance = dragXRef.current;
    if (!movedRef.current) {
      // 클릭으로 판정 → 해당 앨범 열기
      if (pressedIndexRef.current >= 0) {
        const item = items[pressedIndexRef.current];
        if (item) onItemClick?.(item);
      }
    } else {
      // 드래그 → 다음/이전으로 이동
      const currentIndex = indexRef.current;
      let nextIndex = currentIndex;
      if (dragDistance < -50) {
        nextIndex = Math.min(itemCount - 1, currentIndex + 1);
      } else if (dragDistance > 50) {
        nextIndex = Math.max(0, currentIndex - 1);
      }
      setIndex(nextIndex);
    }
    setIsDragging(false);
    setDragX(0);
    dragXRef.current = 0;
  }

  return (
    <div>
      <div ref={viewRef} onPointerDown={handlePointerDown} onPointerMove={handlePointerMove} onPointerUp={handlePointerUp} onPointerCancel={handlePointerUp} className="touch-none select-none overflow-hidden">
        <div className="flex gap-3 transition-transform duration-300" style={{ transform: `translateX(${trackX}px)`, transitionDuration: isDragging ? "0ms" : "300ms" }}>
          {items.map(function (item, slideIndex) {
            return (
              <div key={`${item.id}-${slideIndex}`} data-slide-index={slideIndex} className="relative w-[78%] shrink-0 overflow-hidden rounded-lg bg-slate-100 text-left">
                <div className="aspect-video w-full overflow-hidden">
                  <img src={item.imageUrl} alt={item.title} loading="lazy" draggable={false} className="h-full w-full object-cover" />
                </div>
                <div className="pointer-events-none absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/70 to-transparent p-3">
                  <p className="truncate text-sm font-semibold text-white">
                    {item.title}
                  </p>
                  {item.date && (
                    <p className="text-xs text-white/80">{item.date}</p>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </div>
      {itemCount > 1 && (
        <div className="mt-3 flex justify-center gap-1.5">
          {items.map(function (_, dotIndex) {
            const dotClassName = `h-2 rounded-full transition-all ${dotIndex === clampedIndex ? "w-5 bg-brand-primary" : "w-2 bg-slate-300"}`;
            return <button key={dotIndex} type="button" aria-label={dotIndex + 1 + "번째 앨범"} onClick={() => setIndex(dotIndex)} className={dotClassName} />;
          })}
        </div>
      )}
    </div>
  );
}

function GalleryAsymmetricGrid({
  items,
  onItemClick,
  emptyText = "등록된 앨범이 없습니다.",
}: Readonly<GalleryAsymmetricGridProps>) {
  if (items.length === 0) {
    return (
      <p className="py-10 text-center text-sm text-gray-400">{emptyText}</p>
    );
  }

  const main = items[0];
  const subItems = items.slice(1, 5);

  return (
    <div>
      {/* PC: 비대칭 그리드 */}
      <div className="hidden gap-4 lg:flex">
        <button type="button" onClick={function () { onItemClick?.(main); }} className="group relative w-1/2 overflow-hidden rounded-lg bg-slate-100 text-left">
          <img src={main.imageUrl} alt={main.title} loading="lazy" className="aspect-[4/3] w-full object-cover transition-transform duration-500 group-hover:scale-105" />
          <div className="absolute inset-0 bg-gradient-to-t from-black/60 via-transparent to-transparent" />
          <div className="absolute bottom-4 left-4 right-4">
            <p className="text-lg font-bold text-white drop-shadow">
              {main.title}
            </p>
            {main.date && <p className="text-xs text-white/80">{main.date}</p>}
          </div>
        </button>
        <div className="grid w-1/2 grid-cols-2 gap-4">
          {subItems.map(function (item, subIndex) {
            return (
              <button key={`${item.id}-${subIndex}`} type="button" onClick={function () { onItemClick?.(item); }} className="group relative overflow-hidden rounded-lg bg-slate-100 text-left">
                <img src={item.imageUrl} alt={item.title} loading="lazy" className="aspect-[4/3] w-full object-cover transition-transform duration-500 group-hover:scale-105" />
                <div className="absolute inset-0 bg-gradient-to-t from-black/60 via-transparent to-transparent opacity-0 transition-opacity group-hover:opacity-100" />
                <div className="absolute bottom-3 left-3 right-3 opacity-0 transition-opacity group-hover:opacity-100">
                  <p className="text-sm font-bold text-white drop-shadow">
                    {item.title}
                  </p>
                  {item.date && (
                    <p className="text-xs text-white/80">{item.date}</p>
                  )}
                </div>
              </button>
            );
          })}
          {subItems.length < 4 &&
            Array.from({ length: 4 - subItems.length }).map(function (_, placeholderIndex) {
              return (
                <div key={`placeholder-${placeholderIndex}`} className="aspect-[4/3] rounded-lg bg-slate-100" />
              );
            })}
        </div>
      </div>

      {/* 모바일: 드래그 캐러셀 */}
      <div className="lg:hidden">
        <MobileGalleryCarousel items={items} onItemClick={onItemClick} />
      </div>
    </div>
  );
}

export default function OfficialIndexPage() {
  const { indexData, loading, error, loadIndexData } = useOfficialIndexData();
  const navigate = useNavigate();
  const [currentSlideIndex, setCurrentSlideIndex] = useState(0);
  const slides = Array.isArray(indexData.slideBanners)
    ? indexData.slideBanners
    : [];
  const slideCount = slides.length;

  useEffect(
    function () {
      loadIndexData();
    },
    [loadIndexData],
  );

  useEffect(
    function () {
      if (slideCount === 0) return;
      const intervalId = globalThis.setInterval(function () {
        setCurrentSlideIndex(function (previousIndex) {
          return (previousIndex + 1) % slideCount;
        });
      }, 5000);
      return function () {
        globalThis.clearInterval(intervalId);
      };
    },
    [slideCount],
  );

  const dragXRef = useRef<number | null>(null);
  function handlePrev() {
    setCurrentSlideIndex(function (previousIndex) {
      return (previousIndex - 1 + slideCount) % slideCount;
    });
  }
  function handleNext() {
    setCurrentSlideIndex(function (previousIndex) {
      return (previousIndex + 1) % slideCount;
    });
  }
  function handleDragEnd() {
    dragXRef.current = null;
  }
  function handleMouseDown(event: React.MouseEvent) {
    if (event.button === 0) dragXRef.current = event.clientX;
  }
  function handleMouseMove(event: React.MouseEvent) {
    if (dragXRef.current === null) return;
    if ((event.buttons & 1) !== 1) {
      dragXRef.current = null;
      return;
    }
    const dragDistance = event.clientX - dragXRef.current;
    if (Math.abs(dragDistance) < 40) return;
    dragDistance > 0 ? handlePrev() : handleNext();
    dragXRef.current = null;
  }
  function handleTouchStart(event: React.TouchEvent) {
    dragXRef.current = event.touches[0]?.clientX ?? null;
  }
  function handleTouchMove(event: React.TouchEvent) {
    const clientX = event.touches[0]?.clientX;
    if (dragXRef.current === null || clientX === undefined) return;
    const dragDistance = clientX - dragXRef.current;
    if (Math.abs(dragDistance) < 40) return;
    dragDistance > 0 ? handlePrev() : handleNext();
    dragXRef.current = null;
  }

  return (
    <>
      <OfficialIndexPopup popups={ Array.isArray(indexData.popupBanners) ? indexData.popupBanners : [] } />

      {/* 조회 실패 안내: 빈 화면 대신 원인과 재시도를 제공한다. */}
      {error && (
        <section className="border-b border-red-100 bg-red-50">
          <div className="container mx-auto flex flex-wrap items-center justify-between gap-3 px-6 py-3 text-sm text-red-700">
            <span>{error}</span>
            <button type="button" onClick={loadIndexData} disabled={loading} className="shrink-0 border border-red-300 bg-white px-3 py-1 text-xs font-semibold text-red-700 hover:bg-red-100 disabled:cursor-not-allowed disabled:opacity-60" >
              다시 시도
            </button>
          </div>
        </section>
      )}

      {/* Hero */}
      <section className="relative overflow-hidden min-h-[260px] md:min-h-[360px] lg:min-h-[480px] bg-[#0f1c3f]">
        {slideCount === 0 && (
          <div className="absolute inset-0 flex items-center justify-center text-white/60 text-sm">
            {loading ? "배너를 불러오는 중입니다." : "등록된 슬라이드 배너가 없습니다."}
          </div>
        )}
        {slideCount > 0 && (
          <section className="relative h-[260px] md:h-[360px] lg:h-[480px] w-full select-none" style={{ touchAction: "pan-y" }} aria-label="슬라이드 배너" aria-roledescription="carousel" tabIndex={0} onKeyDown={(event) => { if (event.key === "ArrowLeft") handlePrev(); if (event.key === "ArrowRight") handleNext(); }} onMouseDown={handleMouseDown} onMouseMove={handleMouseMove} onMouseUp={handleDragEnd} onMouseLeave={handleDragEnd} onTouchStart={handleTouchStart} onTouchMove={handleTouchMove} onTouchEnd={handleDragEnd}>
            {slides.map(function (banner) {
              const opacityClassName =
                banner.id === slides[currentSlideIndex]?.id ? "opacity-100" : "opacity-0";
              return (
                <div key={banner.id} className={`absolute inset-0 transition-opacity duration-700 ${opacityClassName}`}>
                  <img src={resolveImageUrl(banner.imageUrl, "/img/church-bg.svg")} alt={toSafeText(banner.title)} className="h-full w-full object-contain" />
                  {/* 하단 그라데이션 마스크 (버튼 가독성) */}
                  <div className="absolute inset-0 bg-gradient-to-t from-black/50 via-transparent to-transparent" />
                  <div className="absolute bottom-12 left-1/2 -translate-x-1/2">
                    <Link to={"/news/banner/view?rqstNo=" + toSafeText(banner.id)} className="inline-block border-2 border-white/70 px-6 py-2 text-base text-white transition-colors hover:bg-white/20">
                      자세히보기
                    </Link>
                  </div>
                </div>
              );
            })}
            <button type="button" onClick={handlePrev} className="absolute left-2 top-1/2 z-10 hidden -translate-y-1/2 items-center justify-center sm:flex">
              <ChevronLeft className="h-20 w-20 text-white drop-shadow-md" strokeWidth={2.5} />
            </button>
            <button type="button" onClick={handleNext} className="absolute right-2 top-1/2 z-10 hidden -translate-y-1/2 items-center justify-center sm:flex">
              <ChevronRight className="h-20 w-20 text-white drop-shadow-md" strokeWidth={2.5} />
            </button>
            {slideCount > 1 && (
              <div className="absolute bottom-3 left-1/2 z-10 flex -translate-x-1/2 items-center gap-2" role="tablist" aria-label="슬라이드 인디케이터">
                {slides.map(function (banner, index) {
                  const indicatorClassName = `h-2.5 w-6 rounded-[3px] border transition-colors ${index === currentSlideIndex ? "border-white bg-white" : "border-white/70 bg-transparent hover:bg-white/30"}`;
                  return <button type="button" key={banner.id} role="tab" aria-selected={index === currentSlideIndex} aria-label={index + 1 + "번째 슬라이드"} onClick={() => setCurrentSlideIndex(index)} className={indicatorClassName} />;
                })}
              </div>
            )}
          </section>
        )}
      </section>

      {/* 실시간 방송 중일 때만 노출되는 라이브 배너 (퀵메뉴 상단) */}
      <LiveBanner />

      {/* Quick Menu */}
      <section className="bg-white py-10 border-b border-gray-100">
        <div className="container mx-auto px-6 space-y-8">
          <div className="space-y-2 text-center">
            <p className="text-xs font-semibold tracking-[0.3em] text-gray-400">
              DASARANG CHURCH
            </p>
            <h2 className="text-2xl font-bold text-brand-dark lg:text-3xl">
              다사랑교회
            </h2>
            <p className="font-semibold text-brand-dark">
              예배와 찬양이 중심이 된 교회입니다.
            </p>
          </div>
          <div className="grid grid-cols-3 gap-6 sm:gap-8 lg:grid-cols-6">
            {QUICK_MENUS.map(function (menu) {
              const Icon = menu.icon;
              return (
                <Link to={menu.to} key={menu.label} className="group flex flex-col items-center gap-2.5 text-center">
                  <span className="flex h-16 w-16 items-center justify-center rounded-full bg-brand-primary/10 text-brand-primary transition-colors group-hover:bg-brand-primary group-hover:text-white">
                    <Icon className="h-7 w-7" />
                  </span>
                  <span className="text-sm font-semibold text-gray-700 group-hover:text-brand-primary">
                    {menu.label}
                  </span>
                </Link>
              );
            })}
          </div>
        </div>
      </section>

      {/* 새가족 안내 6단계 프로세스 (상당교회 '처음오셨나요?' 벤치마킹) */}
      <NewBelieverSection />

      {/* 방송설교 탭 섹션 + 교회소개 (참고이미지 BROADCAST 구조) */}
      <section className="py-7 bg-white">
        <div className="container mx-auto px-6 space-y-6">
          {/* 환영합니다 섹션 헤더 (가운데 정렬) */}
          <div className="space-y-2 text-center">
            <h2 className="text-2xl font-bold text-brand-dark lg:text-3xl">
              환영합니다
            </h2>
            <p className="text-base text-gray-500">
              다사랑교회에 오신 모든 분들을 주님의 이름으로 진심으로 환영합니다.
            </p>
          </div>
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <SermonTabSection />
            {/* 예배시간 안내 */}
            <div className="flex flex-col gap-3">
              <div className="flex items-center justify-between">
                <h3 className="flex items-center gap-2 font-bold text-brand-dark text-lg">
                  <Clock className="h-4 w-4 text-brand-primary" />
                  예배시간
                </h3>
                <Link to="/worship/time" className="text-base font-bold text-brand-primary hover:underline">
                  + 더보기
                </Link>
              </div>
              <ul className="flex flex-1 flex-col divide-y divide-slate-200 border border-slate-200 px-4">
                {WORSHIP_SCHEDULE.map(function (schedule) {
                  return (
                    <li key={schedule.title} className="flex flex-1 items-center gap-3 py-3.5">
                      <span className="w-11 shrink-0 rounded bg-brand-primary/10 px-1.5 py-1 text-center text-[11px] font-bold text-brand-primary">
                        {schedule.day}
                      </span>
                      <span className="shrink-0 text-sm font-semibold text-slate-800">
                        {schedule.title}
                      </span>
                      <span className="mx-1 flex-1 border-b border-slate-300" />
                      <span className="shrink-0 text-sm text-slate-500">
                        {schedule.time}
                      </span>
                    </li>
                  );
                })}
              </ul>
            </div>
          </div>
        </div>
      </section>

      {/* 공지사항 카드 그리드 */}
      <ChurchNewsCarousel
        items={indexData.recentAnnouncements.map(function (announcement) {
          const imageUrl = announcement.imageUrl ? resolveImageUrl(announcement.imageUrl, "") : firstImageSource(announcement.contentHtml);
          return { id: announcement.id, title: announcement.title, date: announcement.date, imageUrl: imageUrl || undefined };
        })}
      />

      {/* 교회소식 (주보 + 성도소식) */}
      <section className="py-14 bg-slate-50">
        <div className="container mx-auto space-y-8 px-6">
          <div className="space-y-2 text-center">
            <h2 className="text-2xl font-bold text-brand-dark lg:text-3xl">
              교회소식
            </h2>
            <p className="text-base text-gray-500">
              다사랑교회의 주요소식을 전합니다.
            </p>
          </div>
          <div className="grid grid-cols-2 items-start gap-4 lg:gap-8">
            {/* 주보 */}
            <div className="flex flex-col gap-3">
              <div className="flex items-center justify-between">
                <h3 className="flex items-center gap-2 font-bold text-brand-dark text-lg">
                  <BookOpen className="h-4 w-4 text-brand-primary" />
                  주보
                </h3>
                <Link to="/news/bulletin" className="text-base font-bold text-brand-primary hover:underline">
                  + 더보기
                </Link>
              </div>
              <div className="bg-white border border-slate-200 p-4 flex-1 min-h-0 overflow-y-auto">
                <ul className="divide-y divide-gray-100">
                  {(indexData.recentBulletins.length > 0
                    ? indexData.recentBulletins
                    : [{ id: "", title: "등록된 주보가 없습니다.", date: "" }]
                  ).map(function (bulletin, bulletinIndex) {
                    return (
                      <li key={toSafeText(bulletin.id) || bulletinIndex} className="py-2.5 flex items-center justify-between gap-4">
                        <Link to={bulletin.id ? `/news/bulletin/view?rqstNo=${toSafeText(bulletin.id)}` : "/news/bulletin"} className="text-sm text-gray-700 hover:text-brand-primary truncate">
                          {toSafeText(bulletin.title)}
                        </Link>
                        <span className="text-xs text-gray-400 shrink-0">
                          {toSafeText(bulletin.date)}
                        </span>
                      </li>
                    );
                  })}
                </ul>
              </div>
            </div>

            {/* 성도소식 */}
            <MemberNewsWidget />
          </div>
        </div>
      </section>

      {/* 다사랑앨범 */}
      <section className="bg-white py-14">
        <div className="container mx-auto space-y-8 px-6">
          <div className="relative space-y-2 text-center">
            <h2 className="text-2xl font-bold text-brand-dark lg:text-3xl">
              다사랑앨범
            </h2>
            <p className="text-base text-gray-500">
              다사랑교회의 주요 활동소식을 전합니다.
            </p>
            <Link to="/news/gallery" className="absolute right-0 top-1 text-base font-bold text-brand-primary hover:underline">
              + 더보기
            </Link>
          </div>
          <GalleryAsymmetricGrid
            items={indexData.recentGalleries.map(function (gallery, galleryIndex) {
              const imageUrl = resolveImageUrl(gallery.imageUrl || firstImageSource(gallery.contentHtml), GF[galleryIndex % GF.length]);
              return { id: toSafeText(gallery.id), title: toSafeText(gallery.title), imageUrl, date: toSafeText(gallery.date) };
            })}
            onItemClick={(item) => navigate(`/news/gallery/view?rqstNo=${toSafeText(item.id)}`)}
            emptyText="앨범 준비 중"
          />
        </div>
      </section>
    </>
  );
}
