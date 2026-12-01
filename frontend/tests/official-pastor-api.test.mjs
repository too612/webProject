import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const API_URL = new URL("../src/official/about/pastor/pastorApi.ts", import.meta.url);

function loadApi(respond) {
  const source = readFileSync(API_URL, "utf8");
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
    FormData,
    Blob,
    require(name) {
      if (name.endsWith("api.client")) return { default: client };
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return { api: exports.pastorApi, calls };
}

const profile = {
  tenantId: 1,
  branchId: 1,
  corpName: "Church",
  businessRegistrationNumber: "123-45-67890",
  chiefName: "Pastor",
  introduction: "<p>소개</p>",
  displayMode: "split-editor-image",
};

test("목회자 프로필 조회는 객체와 미등록(null)을 구분한다", async () => {
  const loaded = loadApi(async () => ({ data: { success: true, data: profile, statusCode: 200 } }));
  assert.deepEqual(JSON.parse(JSON.stringify(await loaded.api.getInfo())), profile);
  assert.equal(loaded.calls[0].method, "get");
  assert.equal(loaded.calls[0].url, "/official/about/pastor/getInfo");

  const empty = loadApi(async () => ({ data: { success: true, data: null, statusCode: 200 } }));
  assert.equal(await empty.api.getInfo(), null);
});

test("목회자 프로필 조회는 업무 실패와 형식 오류를 오류로 전달한다", async () => {
  const failed = loadApi(async () => ({
    data: { success: false, data: null, message: "조회 응답 실패", statusCode: 400 },
  }));
  await assert.rejects(() => failed.api.getInfo(), /조회 응답 실패/);

  // 서버 메시지가 없으면 Hook이 작업별 기본 문구를 붙일 수 있도록 빈 메시지로 던진다.
  const silent = loadApi(async () => ({ data: { success: false, data: null } }));
  await assert.rejects(() => silent.api.getInfo(), (error) => error.message === "");

  const malformed = loadApi(async () => ({ data: { success: true, data: [] } }));
  await assert.rejects(() => malformed.api.getInfo(), /응답 형식이 올바르지 않습니다/);

  const primitive = loadApi(async () => ({ data: { success: true, data: "profile" } }));
  await assert.rejects(() => primitive.api.getInfo(), /응답 형식이 올바르지 않습니다/);
});

test("목회자 등록·수정은 멀티파트로 보내고 업무 실패를 오류로 전달한다", async () => {
  const request = { ...profile, attachmentMaxFiles: 1 };

  const created = loadApi(async () => ({ data: { success: true, statusCode: 200 } }));
  await created.api.setCreate(request, []);
  assert.equal(created.calls[0].method, "post");
  assert.equal(created.calls[0].url, "/official/about/pastor/setCreate");
  const createFormData = created.calls[0].rest[0];
  assert.ok(createFormData instanceof FormData);
  assert.ok(createFormData.get("request") instanceof Blob);

  const updated = loadApi(async () => ({ data: { success: true, statusCode: 200 } }));
  await updated.api.setUpdate({ ...request, deletedFileIds: [3] }, []);
  assert.equal(updated.calls[0].method, "put");
  assert.equal(updated.calls[0].url, "/official/about/pastor/setUpdate");

  const failing = loadApi(async () => ({
    data: { success: false, message: "저장 실패", statusCode: 400 },
  }));
  await assert.rejects(() => failing.api.setCreate(request, []), /저장 실패/);
  await assert.rejects(() => failing.api.setUpdate(request, []), /저장 실패/);
});

test("목회자 삭제는 성공 시 완료하고 업무 실패를 오류로 전달한다", async () => {
  const removed = loadApi(async () => ({ data: { success: true, statusCode: 200 } }));
  await removed.api.delRemove();
  assert.equal(removed.calls[0].method, "delete");
  assert.equal(removed.calls[0].url, "/official/about/pastor/delRemove");

  const failing = loadApi(async () => ({ data: { success: false, message: "삭제 실패" } }));
  await assert.rejects(() => failing.api.delRemove(), /삭제 실패/);
});
