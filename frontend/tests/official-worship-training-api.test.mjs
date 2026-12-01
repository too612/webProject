import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const SRC_BASE = new URL("../src/official/", import.meta.url);

const LIVE_API = {
  apiPath: "worship/live/liveApi.ts",
  apiName: "liveApi",
  modelPath: "worship/live/liveModel.ts",
  modelImport: "./liveModel",
};

const TIME_API = {
  apiPath: "worship/time/worshipTimeApi.ts",
  apiName: "worshipTimeApi",
  modelPath: "worship/time/worshipTimeModel.ts",
  modelImport: "./worshipTimeModel",
};

const TRAINING_DOMAINS = [
  {
    label: "셀가족공동체",
    api: {
      apiPath: "training/cellgroup/cellGroupApi.ts",
      apiName: "cellGroupApi",
      modelPath: "training/cellgroup/cellGroupModel.ts",
      modelImport: "./cellGroupModel",
    },
    method: "getCellGroupContent",
    url: "/official/training/cellgroup",
    content: {
      headline: "셀가족 공동체",
      summary: "말씀과 교제로 연결된 공동체",
      categories: [{ code: "MEN", name: "남성공동체" }],
      groups: [
        {
          categoryCode: "MEN",
          categoryName: "남성공동체",
          title: "남A1셀",
          description: "아빠들의 모임",
          members: [{ name: "김성도", role: "리더" }],
        },
      ],
    },
  },
  {
    label: "양육과정",
    api: {
      apiPath: "training/course/courseApi.ts",
      apiName: "courseApi",
      modelPath: "training/course/courseModel.ts",
      modelImport: "./courseModel",
    },
    method: "getCourseContent",
    url: "/official/training/course",
    content: { headline: "두날개", summary: "양육 여정", steps: [] },
  },
  {
    label: "섬기는공동체",
    api: {
      apiPath: "training/servicegroup/serviceGroupApi.ts",
      apiName: "serviceGroupApi",
      modelPath: "training/servicegroup/serviceGroupModel.ts",
      modelImport: "./serviceGroupModel",
    },
    method: "getServiceGroupContent",
    url: "/official/training/servicegroup",
    content: {
      headline: "섬기는 공동체",
      summary: "각 부서는 공동체의 사역을 섬깁니다.",
      groups: [
        {
          title: "찬양팀",
          description: "예배를 섬깁니다",
          members: [{ name: "이성도", role: "팀원" }],
        },
      ],
    },
  },
];

function transpile(relativePath) {
  const source = readFileSync(new URL(relativePath, SRC_BASE), "utf8");
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  });
  return outputText;
}

function loadModel(relativePath) {
  const exports = {};
  vm.runInNewContext(transpile(relativePath), { exports });
  return exports;
}

function loadApi(meta, respond) {
  const model = loadModel(meta.modelPath);
  const exports = {};
  const calls = [];
  const client = {};
  for (const method of ["get", "post", "put", "delete"]) {
    client[method] = (url, ...rest) => {
      calls.push({ method, url, rest });
      return respond({ method, url, rest });
    };
  }
  vm.runInNewContext(transpile(meta.apiPath), {
    exports,
    require(name) {
      if (name.endsWith("api.client")) return { default: client };
      if (name.endsWith("apiError")) {
        return {
          getApiErrorMessage: (error, fallback) => (error && error.message) || fallback,
        };
      }
      if (name === meta.modelImport) return model;
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return { api: exports[meta.apiName], calls };
}

const ok = (data, message = "성공") => ({
  data: { success: true, data, message, statusCode: 200 },
});
const fail = (message) => ({
  data: { success: false, data: null, message, statusCode: 500 },
});
const plain = (value) => JSON.parse(JSON.stringify(value));

test("온라인 예배 API는 업무 실패와 배열 형식 오류를 오류로 전달한다", async () => {
  const items = [{ tabType: "sunday_day", title: "주일낮예배", videoId: "abc123" }];

  const loaded = loadApi(LIVE_API, async () => ok(items));
  assert.deepEqual(plain(await loaded.api.getLiveItems("sunday_day")), items);
  assert.equal(loaded.calls[0].method, "get");
  assert.equal(loaded.calls[0].url, "/official/worship/live");
  assert.equal(loaded.calls[0].rest[0].params.category, "sunday_day");

  const failed = loadApi(LIVE_API, async () => fail("유튜브 연동에 실패했습니다."));
  await assert.rejects(
    () => failed.api.getLiveItems("sunday_day"),
    /유튜브 연동에 실패했습니다\./,
  );

  const broken = loadApi(LIVE_API, async () => ok({ items: [] }));
  await assert.rejects(
    () => broken.api.getLiveItems("sunday_day"),
    /온라인 예배 응답 형식이 올바르지 않습니다\./,
  );

  const partialRow = loadApi(LIVE_API, async () => ok(["sunday_day"]));
  await assert.rejects(
    () => partialRow.api.getLiveItems("sunday_day"),
    /온라인 예배 응답 형식이 올바르지 않습니다\./,
  );
});

test("라이브 방송 상태는 방송 중 아님을 정상으로 두고 실패·형식 오류만 거부한다", async () => {
  const idle = loadApi(LIVE_API, async () => ok({ live: false, available: true }));
  assert.deepEqual(plain(await idle.api.getLiveStreamStatus()), {
    live: false,
    available: true,
  });

  const unavailable = loadApi(LIVE_API, async () =>
    ok({ live: false, available: false, channelUrl: "https://youtube.com/@dsr" }),
  );
  assert.equal((await unavailable.api.getLiveStreamStatus()).available, false);

  const failed = loadApi(LIVE_API, async () => fail(""));
  await assert.rejects(
    () => failed.api.getLiveStreamStatus(),
    /라이브 방송 상태 조회에 실패했습니다\./,
  );

  const broken = loadApi(LIVE_API, async () => ok(null));
  await assert.rejects(
    () => broken.api.getLiveStreamStatus(),
    /라이브 방송 상태 응답 형식이 올바르지 않습니다\./,
  );
});

test("예배시간 API는 조회·저장·삭제 응답의 success를 확인한다", async () => {
  const items = [
    { timeId: 1, category: "주일", title: "주일오전 축제예배", time: "11:00", location: "본당" },
  ];

  const saved = loadApi(TIME_API, async ({ method }) =>
    method === "get" ? ok(items) : ok(null, "예배시간 정보를 저장했습니다."),
  );
  assert.deepEqual(plain(await saved.api.getWorshipTimeItems()), items);
  await saved.api.setCreate(items);
  await saved.api.setUpdate(items);
  await saved.api.delRemove();

  assert.deepEqual(
    saved.calls.map((call) => `${call.method} ${call.url}`),
    [
      "get /official/worship/time/getInfo",
      "post /official/worship/time/setCreate",
      "put /official/worship/time/setUpdate",
      "delete /official/worship/time/delRemove",
    ],
  );

  const failed = loadApi(TIME_API, async () => fail("로그인이 필요합니다."));
  await assert.rejects(() => failed.api.getWorshipTimeItems(), /로그인이 필요합니다\./);
  await assert.rejects(() => failed.api.setCreate(items), /로그인이 필요합니다\./);
  await assert.rejects(() => failed.api.setUpdate(items), /로그인이 필요합니다\./);
  await assert.rejects(() => failed.api.delRemove(), /로그인이 필요합니다\./);

  const broken = loadApi(TIME_API, async () => ok({ timeId: 1 }));
  await assert.rejects(
    () => broken.api.getWorshipTimeItems(),
    /예배시간 응답 형식이 올바르지 않습니다\./,
  );
});

for (const domain of TRAINING_DOMAINS) {
  test(`${domain.label} API는 미등록과 형식 오류를 구분하고 업무 실패를 전달한다`, async () => {
    const loaded = loadApi(domain.api, async () => ok(domain.content));
    assert.deepEqual(plain(await loaded.api[domain.method]()), domain.content);
    assert.equal(loaded.calls[0].method, "get");
    assert.equal(loaded.calls[0].url, domain.url);

    const empty = loadApi(domain.api, async () => ok(null));
    assert.equal(await empty.api[domain.method](), null);

    const failed = loadApi(domain.api, async () => fail("조회 권한이 없습니다."));
    await assert.rejects(() => failed.api[domain.method](), /조회 권한이 없습니다\./);

    const broken = loadApi(domain.api, async () => ok({ unexpected: true }));
    await assert.rejects(
      () => broken.api[domain.method](),
      new RegExp(`${domain.label} 응답 형식이 올바르지 않습니다\\.`),
    );
  });
}

test("셀가족공동체 API는 nullable DTO 필드를 허용하고 잘못된 선택 필드·구성원을 거부한다", async () => {
  const domain = TRAINING_DOMAINS.find((item) => item.method === "getCellGroupContent");
  const group = {
    ...domain.content.groups[0], deptCode: "D000009", subtitle: null,
    pastorName: null, elderName: null, meetingInfo: null, imageUrl: null,
  };
  const content = { ...domain.content, groups: [group] };
  const loaded = loadApi(domain.api, async () => ok(content));
  assert.deepEqual(plain(await loaded.api.getCellGroupContent()), content);
  for (const invalidGroup of [
    { ...group, imageUrl: 123 },
    { ...group, meetingInfo: {} },
    { ...group, members: [{ name: "구성원" }] },
    { ...group, categoryCode: "UNKNOWN" },
    { ...group, categoryName: "다른 공동체" },
  ]) {
    const invalid = loadApi(domain.api, async () => ok({ ...content, groups: [invalidGroup] }));
    await assert.rejects(() => invalid.api.getCellGroupContent(), /셀가족공동체 응답 형식이 올바르지 않습니다\./);
  }
});

test("셀가족공동체 API는 빈 분류를 보존하고 누락·손상된 분류를 오류로 전달한다", async () => {
  const domain = TRAINING_DOMAINS.find((item) => item.method === "getCellGroupContent");
  const emptyCategory = { ...domain.content, groups: [] };
  const loaded = loadApi(domain.api, async () => ok(emptyCategory));
  assert.deepEqual(plain(await loaded.api.getCellGroupContent()), emptyCategory);
  for (const categories of [undefined, null, [{ code: "", name: "남성공동체" }], [{ code: "MEN", name: 123 }]]) {
    const invalid = loadApi(domain.api, async () => ok({ ...emptyCategory, categories }));
    await assert.rejects(() => invalid.api.getCellGroupContent(), /셀가족공동체 응답 형식이 올바르지 않습니다\./);
  }
});

for (const domain of TRAINING_DOMAINS.filter((item) => item.method !== "getCourseContent")) {
  test(`${domain.label} API는 추가 사진 목록을 검증하고 기존 단일 사진 응답도 허용한다`, async () => {
    for (const imageUrls of [undefined, null, [], ["/photo-one.png", "/photo-two.png"]]) {
      const content = { ...domain.content, groups: [{ ...domain.content.groups[0], imageUrls }] };
      const loaded = loadApi(domain.api, async () => ok(content));
      assert.deepEqual(plain(await loaded.api[domain.method]()), plain(content));
    }
    for (const imageUrls of ["/photo-one.png", [123], [null], [" "]]) {
      const content = { ...domain.content, groups: [{ ...domain.content.groups[0], imageUrls }] };
      const invalid = loadApi(domain.api, async () => ok(content));
      await assert.rejects(() => invalid.api[domain.method](), /응답 형식이 올바르지 않습니다\./);
    }
  });
}

test("대표 사진은 등록 이미지와 추가 사진을 우선하고 조직 코드가 아닌 셀·부서명으로 보완한다", () => {
  const { resolveCellGroupImageUrl } = loadModel("training/cellgroup/cellGroupModel.ts");
  const { resolveServiceGroupImageUrl } = loadModel("training/servicegroup/serviceGroupModel.ts");
  assert.match(resolveCellGroupImageUrl({ deptCode: "D000005", title: "남A1" }), /cellgroup_m01\.png$/);
  assert.match(resolveCellGroupImageUrl({ deptCode: "D000011", title: "여A1셀" }), /cellgroup_w01\.png$/);
  assert.equal(resolveCellGroupImageUrl({ deptCode: "D000009", title: "남전도회" }), undefined);
  assert.match(resolveServiceGroupImageUrl({ deptCode: "D000025", title: "전도국" }), /servicegroup_02\.png$/);
  for (const resolve of [resolveCellGroupImageUrl, resolveServiceGroupImageUrl]) {
    assert.equal(resolve({ title: "새 부서", imageUrl: "/cover.png", imageUrls: ["/extra.png"] }), "/cover.png");
    assert.equal(resolve({ title: "새 부서", imageUrls: ["/extra.png"] }), "/extra.png");
  }
});

test("섬기는공동체 API는 필수 구성원 역할이 빠진 응답을 거부한다", async () => {
  const domain = TRAINING_DOMAINS.find(
    (item) => item.method === "getServiceGroupContent",
  );
  const invalidContent = {
    ...domain.content,
    groups: [
      {
        ...domain.content.groups[0],
        members: [{ name: "이성도" }],
      },
    ],
  };
  const invalid = loadApi(domain.api, async () => ok(invalidContent));

  await assert.rejects(
    () => invalid.api[domain.method](),
    /섬기는공동체 응답 형식이 올바르지 않습니다\./,
  );
});

test("부서 안내는 실제 소개를 보존하고 기본 문구·미등록 부서는 활동 안내로 보완한다", () => {
  const { toServiceGroupGuide } = loadModel("training/servicegroup/serviceGroupModel.ts");
  const titles = ["전도국", "정착국", "찬양국", "예배국", "기도국", "양육훈련국", "선교국", "복지국", "교육국", "차량국", "재생산국", "재정부"];
  const guides = titles.map((title) => toServiceGroupGuide({
    title, description: `${title} 소개`, members: [],
  }));
  assert.equal(new Set(guides.map((guide) => guide.tagline)).size, titles.length);
  guides.forEach((guide, index) => {
    assert.notEqual(guide.introduction, `${titles[index]} 소개`);
    assert.ok(guide.activities.length > 0);
    assert.ok(guide.participation.length > 0);
  });
  const registered = toServiceGroupGuide({
    title: "전도국", description: "  등록된 실제 부서 소개  ", members: [],
  });
  assert.equal(registered.introduction, "등록된 실제 부서 소개");
  const unknown = toServiceGroupGuide({ title: "새로운섬김국", description: "", members: [] });
  assert.ok(unknown.introduction.length > 0);
  assert.ok(unknown.activities.length > 0);
});

test("양육과정의 서버 자리표시자는 기본 안내로 처리하고 다른 DTO는 오류로 알린다", async () => {
  const course = TRAINING_DOMAINS.find((domain) => domain.method === "getCourseContent");
  const placeholder = loadApi(course.api, async () =>
    ok({ id: 1, title: "Course", content: "Course content template" }),
  );
  assert.equal(await placeholder.api.getCourseContent(), null);

  const otherDto = loadApi(course.api, async () =>
    ok({ id: 2, title: "과정", content: "저장된 내용" }),
  );
  await assert.rejects(
    () => otherDto.api.getCourseContent(),
    /양육과정 응답 형식이 올바르지 않습니다\./,
  );
});
