export type WorshipTimeItem = {
  timeId?: number;
  category?: string;
  title?: string;
  time?: string;
  note?: string;
  location?: string;
  orderNo?: number;
};

export type WorshipTimeRequest = WorshipTimeItem[];

export const WORSHIP_TIME_PAGE_TITLE = '예배시간';
export const WORSHIP_TIME_PAGE_DESCRIPTION =
  '하나님께 드리는 거룩한 예배와 모임의 시간을 안내드립니다.';

export type WorshipTimeSectionKey = 'sunday' | 'nextgen' | 'weekday';

export type WorshipTimeSection = {
  key: WorshipTimeSectionKey;
  title: string;
  headers: string[];
  includes: (item: WorshipTimeItem) => boolean;
};

export const WORSHIP_TIME_SECTIONS: WorshipTimeSection[] = [
  {
    key: 'sunday',
    title: '주일예배(장년)',
    headers: ['예배명', '예배시간', '장소'],
    includes: (item) =>
      item.title === '주일오전 축제예배' || item.title === '주일저녁 찬양예배',
  },
  {
    key: 'nextgen',
    title: '어린이·청소년 예배',
    headers: ['예배명', '예배시간', '장소'],
    includes: (item) =>
      item.title === '주일학교예배' || item.title === '중고등부예배',
  },
  {
    key: 'weekday',
    title: '주중예배 및 모임',
    headers: ['구분', '예배명', '시간', '장소'],
    includes: () => true,
  },
];

/**
 * 예배시간 목록 응답을 검증한다.
 * 배열이 아니거나 행이 객체가 아니면 빈 목록으로 감추지 않고 오류로 알린다.
 */
export function parseWorshipTimeItems(payload: unknown): WorshipTimeItem[] {
  if (!Array.isArray(payload)) {
    throw new Error('예배시간 응답 형식이 올바르지 않습니다.');
  }
  return payload.map((row) => {
    if (!row || typeof row !== 'object') {
      throw new Error('예배시간 응답 형식이 올바르지 않습니다.');
    }
    return row as WorshipTimeItem;
  });
}
