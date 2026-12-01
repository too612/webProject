import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const CONTRIBUTION_URL = new URL(
  "../src/official/about/contribution/contributionApi.ts",
  import.meta.url,
);
const LOCATION_URL = new URL(
  "../src/official/about/location/locationApi.ts",
  import.meta.url,
);

function loadApi(fileUrl, exportName, respond) {
  const source = readFileSync(fileUrl, "utf8");
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  });
  const exports = {};
  const calls = [];
  const client = {};
  for (const method of ["get", "post", "put", "delete"]) {
    client[method] = (url, ...rest) => {
      calls.push({ method, url, rest });
      return respond({ method, url, rest });
    };
  }
  vm.runInNewContext(outputText, {
    exports,
    require(name) {
      if (name.endsWith("api.client")) return { default: client };
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return { api: exports[exportName], calls };
}

const contribution = {
  title: "헌금 안내",
  subtitle: "헌금은 감사와 기쁨으로 드립니다.",
  namingGuide: "입금자명은 이름 + 헌금 종류로 입력합니다.",
  namingExample: "홍길동십일조",
  accounts: [
    {
      accountType: "십일조",
      accountLabel: "십일조",
      bankName: "다사랑은행",
      accountNumber: "123-456-789012",
      accountHolder: "다사랑교회",
    },
  ],
  rules: [{ purpose: "십일조", abbreviation: "십" }],
};

const location = {
  title: "오시는 길",
  subtitle: "다사랑교회",
  address: "경기도 오산시 예시로 1",
  phone: "031-000-0000",
  hours: "주일 09:00 ~ 18:00",
  notice: "주차는 지하 주차장을 이용해 주세요.",
  naverMapUrl: "https://map.naver.com/example",
  kakaoMapUrl: "https://map.kakao.com/example",
  lat: 37.1498,
  lng: 127.0773,
};

test("헌금 안내 조회는 객체와 미등록(null)을 구분한다", async () => {
  const loaded = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: true, data: contribution, statusCode: 200 },
  }));
  assert.deepEqual(JSON.parse(JSON.stringify(await loaded.api.getInfo())), contribution);
  assert.equal(loaded.calls[0].method, "get");
  assert.equal(loaded.calls[0].url, "/official/about/contribution");

  const empty = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: true, data: null, statusCode: 200 },
  }));
  assert.equal(await empty.api.getInfo(), null);
});

test("헌금 안내 조회는 업무 실패와 형식 오류를 오류로 전달한다", async () => {
  const failed = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: false, data: null, message: "조회 응답 실패", statusCode: 400 },
  }));
  await assert.rejects(() => failed.api.getInfo(), /조회 응답 실패/);

  // 서버 메시지가 없으면 Hook이 기본 문구를 붙일 수 있도록 빈 메시지로 던진다.
  const silent = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: false, data: null },
  }));
  await assert.rejects(() => silent.api.getInfo(), (error) => error.message === "");

  const malformed = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: true, data: [] },
  }));
  await assert.rejects(() => malformed.api.getInfo(), /응답 형식이 올바르지 않습니다/);

  const brokenAccount = loadApi(CONTRIBUTION_URL, "contributionApi", async () => ({
    data: { success: true, data: { ...contribution, accounts: [{ accountType: "십일조" }] } },
  }));
  await assert.rejects(
    () => brokenAccount.api.getInfo(),
    /응답 형식이 올바르지 않습니다/,
  );
});

test("오시는 길 조회는 객체와 미등록(null)을 구분한다", async () => {
  const loaded = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: true, data: location, statusCode: 200 },
  }));
  assert.deepEqual(JSON.parse(JSON.stringify(await loaded.api.getLocationInfo())), location);
  assert.equal(loaded.calls[0].method, "get");
  assert.equal(loaded.calls[0].url, "/official/about/location");

  const empty = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: true, data: null, statusCode: 200 },
  }));
  assert.equal(await empty.api.getLocationInfo(), null);
});

test("오시는 길 조회는 업무 실패와 형식 오류를 오류로 전달한다", async () => {
  const failed = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: false, data: null, message: "조회 실패", statusCode: 500 },
  }));
  await assert.rejects(() => failed.api.getLocationInfo(), /조회 실패/);

  const silent = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: false, data: null },
  }));
  await assert.rejects(
    () => silent.api.getLocationInfo(),
    (error) => error.message === "",
  );

  const missingAddress = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: true, data: { ...location, address: undefined } },
  }));
  await assert.rejects(
    () => missingAddress.api.getLocationInfo(),
    /응답 형식이 올바르지 않습니다/,
  );

  const stringCoordinate = loadApi(LOCATION_URL, "locationApi", async () => ({
    data: { success: true, data: { ...location, lat: "37.1498" } },
  }));
  await assert.rejects(
    () => stringCoordinate.api.getLocationInfo(),
    /응답 형식이 올바르지 않습니다/,
  );
});
