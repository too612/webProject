import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const MODEL_URL = new URL("../src/official/news/eventcalendar/eventcalendarModel.ts", import.meta.url);
const API_URL = new URL("../src/official/news/eventcalendar/eventcalendarApi.ts", import.meta.url);

function transpile(url) {
  const source = readFileSync(url, "utf8");
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  });
  return outputText;
}

function loadModel() {
  const exports = {};
  vm.runInNewContext(transpile(MODEL_URL), { exports });
  return exports;
}

function loadApi(handler, model = loadModel()) {
  const exports = {};
  const client = { get: handler, post: handler, put: handler, delete: handler };
  vm.runInNewContext(transpile(API_URL), {
    exports,
    require(name) {
      if (name.endsWith("api.client")) return { default: client };
      if (name.endsWith("apiError")) {
        return { getApiErrorMessage: (error, fallback) => (error && error.message) || fallback };
      }
      if (name === "./eventcalendarModel") return model;
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return exports.eventCalendarApi;
}

const EVENTS = [
  {
    eventKey: "E1",
    categoryCd: "201-010",
    categoryName: "주일학교",
    title: "여름성경학교",
    startDtm: "2026-07-20T09:00:00+09:00",
    endDtm: "2026-07-22T18:00:00+09:00",
    allDayYn: "N",
    locationNm: "본당",
    colorCd: "sky",
  },
];

const CATEGORIES = [{ code: "201-010", codeName: "주일학교", color: "sky" }];

test("event calendar model rejects non-array and incomplete rows", () => {
  const model = loadModel();
  assert.deepEqual(model.parseChurchEventList(EVENTS), EVENTS);
  assert.deepEqual(model.parseChurchEventCategoryList(CATEGORIES), CATEGORIES);

  for (const invalid of [undefined, null, {}, "rows"]) {
    assert.throws(() => model.parseChurchEventList(invalid), /행사달력 응답 형식이 올바르지 않습니다/);
  }
  assert.throws(() => model.parseChurchEventList([{ title: "no key" }]), /행사달력 응답 형식이 올바르지 않습니다/);

  for (const invalid of [undefined, {}, [null], [{ name: "주일학교" }]]) {
    assert.throws(() => model.parseChurchEventCategoryList(invalid), /행사 구분 응답 형식이 올바르지 않습니다/);
  }
});

test("event calendar list request uses its own endpoint and returns rows", async () => {
  const calls = [];
  const api = loadApi(async (url) => {
    calls.push(url);
    return { data: { success: true, message: "OK", data: EVENTS } };
  });

  const events = await api.getList();
  assert.deepEqual(calls, ["/official/news/eventcalendar/getList"]);
  assert.equal(events.length, 1);
  assert.equal(events[0].eventKey, "E1");
  assert.equal(events[0].categoryName, "주일학교");
});

test("event calendar rejects business failures and invalid response shapes", async () => {
  for (const response of [
    { success: false, message: "조회 실패", data: [] },
    { success: true, message: "OK", data: { events: [] } },
    { success: true, message: "OK", data: [{ title: "no key" }] },
  ]) {
    const api = loadApi(async () => ({ data: response }));
    await assert.rejects(() => api.getList());
  }

  const failedApi = loadApi(async () => ({ data: { success: false, message: "조회 실패", data: [] } }));
  await assert.rejects(() => failedApi.getList(), /조회 실패/);

  const networkApi = loadApi(async () => {
    throw new Error("Network failed");
  });
  await assert.rejects(() => networkApi.getList(), /Network failed/);
});

test("event calendar category request validates its own endpoint and rows", async () => {
  const calls = [];
  const api = loadApi(async (url) => {
    calls.push(url);
    return { data: { success: true, message: "OK", data: CATEGORIES } };
  });

  const categories = await api.getCategoryList();
  assert.deepEqual(calls, ["/official/news/eventcalendar/getCategoryList"]);
  assert.deepEqual(categories, CATEGORIES);

  const invalidApi = loadApi(async () => ({ data: { success: true, message: "OK", data: [{ name: "주일학교" }] } }));
  await assert.rejects(() => invalidApi.getCategoryList());
});

test("event calendar write requests keep their URLs and check the response", async () => {
  const calls = [];
  const api = loadApi(async (url) => {
    calls.push(url);
    return { data: { success: true, message: "OK" } };
  });

  await api.setCreate({ categoryCd: "201-010", title: "부활절", startDtm: "2026-04-05T09:00:00+09:00", endDtm: "2026-04-05T11:00:00+09:00", allDayYn: "N", colorCd: "sky" });
  await api.setUpdate("E1", { eventKey: "E1", categoryCd: "201-010", title: "부활절", startDtm: "2026-04-05T09:00:00+09:00", endDtm: "2026-04-05T11:00:00+09:00", allDayYn: "N", colorCd: "sky" });
  await api.delRemove("E1");

  assert.deepEqual(calls, [
    "/official/news/eventcalendar/setCreate",
    "/official/news/eventcalendar/setUpdate/E1",
    "/official/news/eventcalendar/delRemove/E1",
  ]);

  const failedApi = loadApi(async () => ({ data: { success: false, message: "저장 실패" } }));
  await assert.rejects(() => failedApi.setCreate({ categoryCd: "201-010", title: "부활절" }), /저장 실패/);
  await assert.rejects(() => failedApi.delRemove("E1"), /저장 실패/);
});

