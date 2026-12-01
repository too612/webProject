export type ProcessStep = {
  step: number;
  title: string;
  subtitle: string;
  imageUrl?: string;
  purpose: string;
  target: string;
  duration: string;
  coreValue: string;
  color: string;
};

export type CourseContent = {
  headline: string;
  summary: string;
  galleryImages: string[];
  steps: ProcessStep[];
};

export const COURSE_PATHWAYS = [
  {
    id: "adult",
    label: "성인",
    title: "성인 두날개 프로세스",
    description: "복음을 만나 공동체에 정착하고, 제자로 성장해 다시 제자를 세우는 여정입니다.",
    images: [{ label: "성인", src: "/img/official/training/course/course_01.jpg" }],
    stages: [
      { stage: "전도", title: "행복모임", name: "Happy Meeting", description: "소그룹을 통해 이웃에게 복음을 전합니다." },
      { stage: "정착", title: "새가족 돌봄", name: "New Family Care", description: "새가족이 교회 공동체에 적응하도록 돕습니다." },
      { stage: "양육", title: "양육 과정", name: "Nurturing Course", description: "14주 동안 신앙의 기초와 제자의 삶을 배웁니다." },
      { stage: "제자", title: "제자학교", name: "Disciple School", description: "그리스도의 제자로서 전도와 섬김을 준비합니다." },
      { stage: "재생산", title: "리더캠프와 재생산", name: "Leader Camp & Multiplication", description: "셀리더로 세워지고 다른 리더를 양육하는 두 학기 과정입니다." },
    ],
  },
  {
    id: "youth",
    label: "청소년",
    title: "청소년 두날개 프로세스",
    description: "학교에서 복음을 전하고, 새 친구와 함께 성장해 공동체의 리더로 세워집니다.",
    images: [{ label: "청소년", src: "/img/official/training/course/course_02.jpg" }],
    stages: [
      { stage: "전도", title: "해피스쿨", name: "Happy School", description: "팀으로 학교에 복음을 전하는 8주 과정입니다." },
      { stage: "정착", title: "서번트스쿨", name: "Servant School", description: "새 친구의 공동체 정착을 돕는 섬김이를 훈련합니다." },
      { stage: "양육", title: "점핑스쿨", name: "Jumping School", description: "어메이징캠프 이후 7주 동안 믿음의 기초를 다집니다." },
      { stage: "제자", title: "소어링스쿨", name: "Soaring School", description: "두 학기에 걸쳐 비전과 부르심을 살피는 7주 과정입니다." },
      { stage: "리더", title: "스카잉스쿨", name: "Skying School", description: "행복모임과 셀을 이끌 리더를 준비하는 7주 과정입니다." },
    ],
  },
  {
    id: "children",
    label: "어린이",
    title: "어린이 두날개 프로세스",
    description: "학년에 맞는 과정으로 예수님을 알아가고 친구들을 섬기는 제자로 자랍니다.",
    images: [
      { label: "전학년", src: "/img/official/training/course/course_03.jpg" },
      { label: "고학년", src: "/img/official/training/course/course_04.jpg" },
      { label: "저학년", src: "/img/official/training/course/course_05.jpg" },
    ],
    stages: [
      { stage: "전도", title: "해피키즈", name: "Happy Kids", description: "어린이들이 팀을 이루어 친구들에게 복음을 전합니다." },
      { stage: "정착", title: "키즈 해피가이드", name: "Kids Happy Guide", description: "새 친구에게 교회를 소개하고 정착을 돕는 4주 과정입니다." },
      { stage: "양육", title: "스프링·레이징·그로잉 키즈", name: "Spring / Raising / Growing Kids", description: "학년에 따라 두 학기로 진행하는 6주 기초 양육 과정입니다." },
      { stage: "제자", title: "드림키즈스쿨", name: "Dream Kids School", description: "두 학기의 6주 과정에서 예수님을 주님으로 고백하고 어린이 리더로 자랍니다." },
    ],
  },
] as const;

export const DEFAULT_COURSE_CONTENT: CourseContent = {
  headline: "세계비전두날개프로세스",
  summary:
    "건강한 성도, 건강한 교회를 세우기 위한 탁월한 양육 여정입니다. 회복과 훈련을 거쳐 셀리더·셀교사로 세워져 제자 재생산을 이루는 것이 목표입니다.",
  galleryImages: [
    "/img/official/training/course/course_01.jpg",
    "/img/official/training/course/course_02.jpg",
    "/img/official/training/course/course_03.jpg",
    "/img/official/training/course/course_04.jpg",
    "/img/official/training/course/course_05.jpg",
  ],
  steps: [
    {
      step: 1,
      title: "회복캠프",
      subtitle: "Recovery Camp",
      imageUrl: "/img/official/training/course/course_01.jpg",
      purpose:
        "복음의 본질을 다시 붙잡고 내면 회복을 통해 신앙의 출발점을 정비합니다.",
      target: "새가족 및 신앙 재정비가 필요한 성도",
      duration: "집중 캠프 과정",
      coreValue: "복음의 절대 능력",
      color: "#0f766e",
    },
    {
      step: 2,
      title: "리더캠프",
      subtitle: "Leader Camp",
      imageUrl: "/img/official/training/course/course_02.jpg",
      purpose:
        "섬김의 리더십과 공동체 책임감을 훈련하여 다음 단계를 준비합니다.",
      target: "회복캠프 수료자",
      duration: "집중 캠프 과정",
      coreValue: "섬김과 헌신",
      color: "#0369a1",
    },
    {
      step: 3,
      title: "양육반",
      subtitle: "Nurturing Class",
      imageUrl: "/img/official/training/course/course_03.jpg",
      purpose:
        "성경적 가치관과 신앙 기초를 체계적으로 세우는 양육 과정을 진행합니다.",
      target: "리더캠프 수료자",
      duration: "정기 반별 과정",
      coreValue: "가치관 변화",
      color: "#7c3aed",
    },
    {
      step: 4,
      title: "제자학교",
      subtitle: "Discipleship School",
      imageUrl: "/img/official/training/course/course_04.jpg",
      purpose:
        "훈련된 제자로서 말씀, 전도, 섬김을 삶 속에서 실천하는 역량을 강화합니다.",
      target: "양육반 수료자",
      duration: "학기형 제자훈련 과정",
      coreValue: "제자화 실천",
      color: "#be185d",
    },
    {
      step: 5,
      title: "세계비전제자대학",
      subtitle: "World Vision Disciple College",
      imageUrl: "/img/official/training/course/course_05.jpg",
      purpose:
        "행복모임리더, 셀리더·셀교사로 세워져 제자 재생산과 세계 비전을 확장합니다.",
      target: "제자학교 수료자 및 차세대 사역 리더",
      duration: "심화 리더십 과정",
      coreValue: "세계 비전과 재생산",
      color: "#b45309",
    },
  ],
};
