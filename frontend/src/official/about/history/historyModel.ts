/**
 * File Name   : historyModel
 * Description : 연혁 API·편집 상태 타입과 표시 변환
 */

/****************************************************************************************************
 * type method (조회 응답, 편집 입력 및 저장 요청 계약)
 ****************************************************************************************************/

export type HistoryIdentifier = string | number;

export type HistoryEventItem = {
  eventId?: HistoryIdentifier | null;
  date: string;
  description: string;
  images?: string[];
  imageIds?: (string | number)[];
};

export type HistoryTimelineItem = {
  historyId?: HistoryIdentifier | null;
  year: string;
  events: HistoryEventItem[];
};

export type HistoryContent = {
  timeline: HistoryTimelineItem[];
};

export type HistoryEventRequest = {
  eventId?: HistoryIdentifier | null;
  date: string;
  description: string;
  images?: string[];
};

export type HistoryYearRequest = {
  historyId?: HistoryIdentifier | null;
  year: string;
  events: HistoryEventRequest[];
};

export type HistoryRequest = {
  timeline: HistoryYearRequest[];
  deletedFileIds?: (string | number)[];
};

export type HistoryEditState = {
  timeline: HistoryYearRequest[];
  deletedFileIds: (string | number)[];
};

/****************************************************************************************************
 * tran/data method (조회 결과를 편집 상태로 변환)
 ****************************************************************************************************/

/**
 * 조회 결과를 편집 폼 상태로 복사한다.
 * 이미지 URL과 첨부 ID를 편집 API가 받는 이미지 참조값으로 정규화한다.
 */
export function toHistoryEditState(content: HistoryContent | null): HistoryEditState {
  return {
    timeline: (content?.timeline ?? []).map((item) => ({
      year: item.year,
      historyId: item.historyId,
      events: (item.events ?? []).map((event) => ({
        eventId: event.eventId,
        date: event.date,
        description: event.description,
        images: [...new Set(
          [...(event.images ?? []), ...(event.imageIds ?? []).map(String)]
            .map(normalizeImageReference),
        )],
      })),
    })),
    deletedFileIds: [],
  };
}

/****************************************************************************************************
 * config/constant method (조회 기간과 연도 표시값 계산)
 ****************************************************************************************************/

export type HistoryRange = {
  key: string;
  label: string;
  matchYear: (year: number) => boolean;
};

/**
 * 연도 문자열에서 필터 비교에 사용할 숫자 연도를 추출한다.
 * 형식이 없거나 유효한 양의 연도가 아니면 null을 반환한다.
 */
export const toYearNumber = (value: string): number | null => {
  const yearText = value.replace(/\D/g, "").slice(0, 4);
  const year = Number(yearText);
  return Number.isFinite(year) && year > 0 ? year : null;
};

/**
 * 연혁 데이터 범위에 맞는 전체·10년 단위 필터를 최신 연도부터 구성한다.
 * 1987~1989 구간은 초기 연혁에 맞춘 별도 탭으로 유지한다.
 */
export function getHistoryRangeTabs(
  timeline: HistoryTimelineItem[],
  currentYear = new Date().getFullYear(),
): HistoryRange[] {
  const dataYears = timeline
    .map((item) => toYearNumber(item.year))
    .filter((year): year is number => year !== null);
  const latestYear = Math.max(currentYear, ...dataYears, 2020);
  const latestDecade = Math.floor(latestYear / 10) * 10;
  const decadeTabs: HistoryRange[] = [];

  for (let startYear = 1990; startYear <= latestDecade; startYear += 10) {
    const endYear = startYear + 9;
    const isCurrentDecade =
      startYear >= 2020 && currentYear >= startYear && currentYear <= endYear;
    decadeTabs.push({
      key: `${startYear}-${endYear}`,
      label: isCurrentDecade ? `${startYear}~현재` : `${startYear}~${endYear}`,
      matchYear: (year) => year >= startYear && year <= endYear,
    });
  }

  return [
    { key: "all", label: "전체", matchYear: () => true },
    ...decadeTabs.reverse(),
    {
      key: "1987-1989",
      label: "1987~1989",
      matchYear: (year) => year >= 1987 && year <= 1989,
    },
  ];
}

/**
 * 다운로드 URL과 숫자 첨부 ID를 편집 API가 사용하는 참조값으로 맞춘다.
 */
function normalizeImageReference(image: string): string {
  const fileId = image.match(/^\/api\/common\/files\/(\d+)\/download$/)?.[1];
  const reference = fileId ?? image;
  return /^\d+$/.test(reference) ? BigInt(reference).toString() : reference;
}
