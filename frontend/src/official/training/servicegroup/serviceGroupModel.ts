export type ServiceMember = {
  name: string;
  role: string;
  summary?: string | null;
};

export type ServiceGroup = {
  deptCode?: string | null;
  title: string;
  description: string;
  imageUrl?: string | null;
  imageUrls?: string[] | null;
  leaderName?: string | null;
  leaderRole?: string | null;
  pastorName?: string | null;
  elderName?: string | null;
  members: ServiceMember[];
};

export type ServiceGroupContent = {
  headline: string;
  summary: string;
  parentDepartmentName?: string | null;
  parentDepartmentLeader?: string | null;
  parentDepartmentLeaderRole?: string | null;
  parentDepartmentDescription?: string | null;
  groups: ServiceGroup[];
};

const IMAGE_FALLBACK_BY_DEPARTMENT: Partial<Record<string, string>> = {
  재정: "/img/official/training/servicegroup/servicegroup_01.png",
  전도: "/img/official/training/servicegroup/servicegroup_02.png",
  차량: "/img/official/training/servicegroup/servicegroup_03.png",
  봉사: "/img/official/training/servicegroup/servicegroup_04.png",
  복지: "/img/official/training/servicegroup/servicegroup_04.png",
  새가족: "/img/official/training/servicegroup/servicegroup_05.png",
  정착: "/img/official/training/servicegroup/servicegroup_05.png",
  찬양: "/img/official/training/servicegroup/servicegroup_06.png",
};

export const SERVICE_GROUP_GALLERY_PREVIEW_IMAGES = [
  ...new Set(Object.values(IMAGE_FALLBACK_BY_DEPARTMENT)
    .filter((url): url is string => typeof url === "string")),
].slice(0, 5);

export function resolveServiceGroupImageUrl(group: ServiceGroup): string | undefined {
  const department = group.title.replace(/\s+/g, "").replace(/(국|부|팀)$/, "");
  return group.imageUrl?.trim()
    || group.imageUrls?.find((url) => url.trim())?.trim()
    || IMAGE_FALLBACK_BY_DEPARTMENT[department];
}

export const DEFAULT_SERVICE_GROUP_CONTENT: ServiceGroupContent = {
  headline: "섬기는 공동체",
  summary:
    "각 부서는 예배와 운영, 봉사의 실무를 맡아 공동체가 안정적으로 사역할 수 있도록 섬기고 있습니다.",
  groups: [
    {
      deptCode: "D000003",
      title: "재정팀",
      description:
        "헌금과 회계, 집행 내역을 정리하고 교회 재정 흐름을 안정적으로 관리합니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_01.png",
      members: [],
    },
    {
      deptCode: "D000004",
      title: "전도팀",
      description:
        "지역 전도와 복음 나눔, 전도 행사 지원을 통해 공동체의 외연을 넓히는 사역입니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_02.png",
      members: [],
    },
    {
      deptCode: "D000005",
      title: "차량팀",
      description:
        "예배와 행사 시 차량 운행과 이동 지원을 맡아 성도들의 참여를 돕습니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_03.png",
      members: [],
    },
    {
      deptCode: "D000006",
      title: "봉사팀",
      description:
        "교회 행사와 상시 운영에 필요한 현장 지원과 봉사 인력 조정을 담당합니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_04.png",
      members: [],
    },
    {
      deptCode: "D000007",
      title: "새가족팀",
      description: "새가족 맞이와 초기 정착을 도우며 공동체 연결을 지원합니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_05.png",
      members: [],
    },
    {
      deptCode: "D000008",
      title: "찬양팀",
      description: "예배 찬양과 음악 사역을 준비하며 예배 흐름을 섬깁니다.",
      imageUrl: "/img/official/training/servicegroup/servicegroup_06.png",
      members: [],
    },
  ],
};

export type ServiceGroupGuide = {
  tagline: string;
  introduction: string;
  activities: string[];
  participation: string[];
};

const SERVICE_GROUP_GUIDES: Partial<Record<string, ServiceGroupGuide>> = {
  전도: {
    tagline: "이웃을 향해 먼저 건네는 따뜻한 인사",
    introduction: "복음을 전하는 일은 이웃의 이야기에 귀 기울이는 데서 시작됩니다. 전도국은 교회와 지역을 잇고, 처음 교회를 만나는 분들이 편안하게 다가올 수 있도록 섬깁니다.",
    activities: ["이웃과 관계를 맺고 복음 나눔 준비하기", "초청과 환영을 위한 안내·현장 지원", "만남 이후에도 관심과 기도로 동행하기"],
    participation: ["이웃의 이야기를 듣는 것을 좋아하는 분", "초청 안내와 행사 준비에 손을 보태고 싶은 분", "전도가 처음이어도 함께 배우며 시작하고 싶은 분"],
  },
  정착: {
    tagline: "처음의 낯섦이 함께하는 기쁨이 되도록",
    introduction: "처음 방문한 분이 공동체 안에서 익숙한 얼굴을 만나고 신앙의 걸음을 이어 갈 수 있도록 돕습니다. 정착국은 환영부터 연결까지, 한 사람의 적응 과정에 따뜻하게 동행합니다.",
    activities: ["새가족을 반갑게 맞이하고 교회 생활 안내하기", "공동체와 양육 과정으로 이어지는 연결 돕기", "처음 참여하는 분의 질문과 어려움 살피기"],
    participation: ["먼저 인사하고 사람을 챙기는 일에 마음이 있는 분", "차분하게 안내하고 질문을 들어 줄 수 있는 분", "새가족의 정착을 함께 응원하고 싶은 분"],
  },
  찬양: {
    tagline: "한마음으로 준비하는 찬양의 자리",
    introduction: "노래와 연주로 예배의 고백을 함께 준비합니다. 찬양국은 서로의 소리에 귀 기울이며, 음악을 통해 공동체가 예배에 집중할 수 있도록 섬깁니다.",
    activities: ["찬양과 연주를 위한 개인·팀 준비", "예배 흐름에 맞춘 합주와 협력", "악보와 악기 등 찬양 준비 환경 살피기"],
    participation: ["노래나 악기로 예배를 섬기고 싶은 분", "서로 호흡을 맞추며 꾸준히 준비할 수 있는 분", "음악 사역의 준비와 운영을 돕고 싶은 분"],
  },
  예배: {
    tagline: "보이지 않는 준비로 예배를 세웁니다",
    introduction: "성도들이 예배에 집중할 수 있도록 예배 전후의 환경과 흐름을 살핍니다. 예배국은 작은 준비 하나에도 정성을 담아 질서 있고 편안한 예배의 자리를 돕습니다.",
    activities: ["예배 공간과 안내 동선 점검하기", "예배 진행에 필요한 준비와 현장 협력", "예배 후 정리와 다음 예배 준비 돕기"],
    participation: ["차분하고 세심하게 주변을 살피는 분", "안내와 준비를 통해 예배를 섬기고 싶은 분", "함께 정한 역할과 약속을 성실히 지킬 수 있는 분"],
  },
  기도: {
    tagline: "서로의 삶을 기억하며 함께 기도합니다",
    introduction: "교회와 이웃의 필요를 마음에 품고 기도로 동행합니다. 기도국은 함께 기도할 수 있는 자리를 돕고, 나눠진 기도 제목을 신중하고 소중하게 다룹니다.",
    activities: ["교회와 이웃을 위한 기도 제목 함께 나누기", "기도 모임의 준비와 안내 돕기", "나눔의 비밀을 존중하며 지속적으로 중보하기"],
    participation: ["다른 사람을 위해 꾸준히 기도하고 싶은 분", "나눔을 신중하게 듣고 비밀을 지킬 수 있는 분", "함께 기도하는 습관을 배우고 싶은 분"],
  },
  양육훈련: {
    tagline: "말씀을 배우고 삶으로 이어 가는 여정",
    introduction: "배움이 일상의 실천으로 이어지도록 양육과 훈련의 과정을 돕습니다. 양육훈련국은 참여자들이 과정을 이해하고 서로 격려하며 성장할 수 있도록 곁에서 지원합니다.",
    activities: ["양육 과정 안내와 참여 준비 돕기", "교재·학습 공간 등 교육 환경 준비", "과정 참여자의 질문을 연결하고 배움 격려하기"],
    participation: ["말씀을 배우는 과정에 함께하고 싶은 분", "교육 준비와 일정 안내를 꼼꼼히 도울 수 있는 분", "다른 사람의 성장을 응원하는 분"],
  },
  선교: {
    tagline: "멀리 있는 이웃과도 마음을 잇습니다",
    introduction: "다양한 지역과 문화 속에서 이어지는 복음의 소식에 관심을 기울입니다. 선교국은 선교 현장을 이해하고, 공동체가 기도와 나눔으로 동참할 수 있도록 연결합니다.",
    activities: ["선교 소식을 살피고 공동체에 나누기", "선교를 위한 기도와 참여 안내 돕기", "선교 관련 만남과 나눔의 준비 지원"],
    participation: ["다른 문화와 지역의 이야기에 관심 있는 분", "선교 소식을 정리하고 나누는 일을 돕고 싶은 분", "기도와 실천으로 선교에 동참하고 싶은 분"],
  },
  복지: {
    tagline: "필요를 살피고 사랑을 일상으로 전합니다",
    introduction: "도움이 필요한 이웃을 존중하며 작은 필요부터 함께 살핍니다. 복지국은 상대의 형편과 마음을 배려하고, 나눔이 일회성 관심에 그치지 않도록 섬김을 이어 갑니다.",
    activities: ["이웃의 필요를 세심하게 살피고 담당자에게 연결하기", "나눔 물품과 봉사 활동 준비 돕기", "도움받는 분의 사생활과 존엄을 지키며 동행하기"],
    participation: ["이웃의 형편에 공감하고 경청할 수 있는 분", "물품 준비나 현장 봉사에 참여하고 싶은 분", "상대의 사생활을 존중하며 섬길 수 있는 분"],
  },
  교육: {
    tagline: "다음 걸음의 성장을 함께 응원합니다",
    introduction: "배우는 이의 눈높이에서 신앙을 이해하고 실천하도록 돕습니다. 교육국은 안전하고 따뜻한 배움의 환경을 준비하며, 가르치는 사람과 배우는 사람이 함께 성장하도록 지원합니다.",
    activities: ["교육 활동과 학습 자료 준비 돕기", "참여자의 눈높이에 맞춘 안내와 소통", "안전하고 정돈된 교육 공간 만들기"],
    participation: ["누군가의 배움과 성장을 돕고 싶은 분", "자료와 활동 준비에 재능을 나누고 싶은 분", "책임감 있게 교육 사역을 함께 배우고 싶은 분"],
  },
  차량: {
    tagline: "안전한 이동으로 만남을 이어 줍니다",
    introduction: "예배와 공동체 활동을 향한 이동이 안전하고 편안하도록 돕습니다. 차량국은 운행 준비와 승하차 안내 등 각자의 자리에서 성도들의 이동을 세심하게 살핍니다.",
    activities: ["운행 전 차량과 이동 동선의 안전 확인", "승하차와 주차 안내 등 현장 지원", "담당자와 운행·지원 역할 조율하기"],
    participation: ["안전 수칙을 우선하며 이동을 돕고 싶은 분", "승하차 안내와 현장 지원에 참여할 수 있는 분", "운행 봉사에 필요한 자격과 조건을 담당자와 확인할 분"],
  },
  재생산: {
    tagline: "받은 사랑과 배움을 다음 사람에게",
    introduction: "공동체 안에서 경험한 배움과 섬김이 새로운 동역자에게 이어지도록 돕습니다. 재생산국은 서로의 경험을 나누고, 새로운 역할을 시작하는 사람의 첫걸음에 동행합니다.",
    activities: ["섬김 경험과 배움을 함께 나누기", "새로운 동역자의 역할 이해와 적응 돕기", "사역의 준비 과정과 협력 방법 정리하기"],
    participation: ["배운 것을 다른 사람과 기꺼이 나누는 분", "새로운 동역자의 시작을 응원하고 싶은 분", "작은 역할부터 함께 배우며 성장하고 싶은 분"],
  },
  재정: {
    tagline: "꼼꼼한 준비와 책임 있는 청지기 사역",
    introduction: "공동체에 맡겨진 재정이 질서 있게 관리될 수 있도록 돕습니다. 재정 부서는 정확한 기록과 책임 있는 확인을 중요하게 여기며, 관련 정보의 비밀을 지키며 섬깁니다.",
    activities: ["재정 관련 자료와 증빙 정리 돕기", "정해진 절차에 따른 내역 확인과 기록", "담당자와 업무 범위·권한을 확인하며 협력하기"],
    participation: ["숫자와 자료를 꼼꼼하게 확인하는 분", "정해진 절차와 정보 보호 원칙을 지킬 수 있는 분", "책임감 있게 재정 업무를 배우며 돕고 싶은 분"],
  },
};

const GENERAL_SERVICE_GROUP_GUIDE: ServiceGroupGuide = {
  tagline: "작은 섬김이 모여 공동체의 힘이 됩니다",
  introduction: "서로 다른 재능과 마음을 모아 공동체에 필요한 일을 함께 준비합니다. 맡은 자리에서 서로를 배려하며, 처음 참여하는 분도 자신의 역할을 찾아갈 수 있도록 함께합니다.",
  activities: ["부서의 역할과 필요한 준비 함께 살피기", "담당자와 협력해 공동체 활동 지원하기", "활동 후 경험을 나누고 다음 섬김 준비하기"],
  participation: ["공동체를 위해 자신의 시간과 재능을 나누고 싶은 분", "서로 배려하며 함께 배우고 싶은 분", "작은 역할부터 성실하게 시작하고 싶은 분"],
};

/** 조회된 소개를 우선하고, SQL의 기본 소개 문구만 부서 성격에 맞는 안내로 보완한다. */
export function toServiceGroupGuide(group: ServiceGroup): ServiceGroupGuide {
  const department = group.title.replace(/\s+/g, "").replace(/(국|부|팀)$/, "");
  const guide = SERVICE_GROUP_GUIDES[department] ?? GENERAL_SERVICE_GROUP_GUIDE;
  const description = group.description.trim();
  const isPlaceholder = description === `${group.title} 소개`;
  return {
    ...guide,
    introduction: description && !isPlaceholder ? description : guide.introduction,
  };
}
