import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createServer } from "vite";

let server;
let cacheDir;
let api;
let client;

before(async () => {
  cacheDir = await mkdtemp(join(tmpdir(), "webproject-people-test-"));
  server = await createServer({
    cacheDir,
    server: { middlewareMode: true, hmr: false, watch: null },
    appType: "custom",
  });
  [api, client] = await Promise.all([
    server.ssrLoadModule("/src/official/about/people/peopleApi.ts"),
    server.ssrLoadModule("/src/common/api/api.client.ts"),
  ]);
});

after(async () => {
  await server?.close();
  if (cacheDir) await rm(cacheDir, { recursive: true });
});

test("조회 실패와 잘못된 응답을 기본 소개로 처리하지 않는다", async () => {
  const originalGet = client.default.get;
  try {
    const content = {
      headline: "소개", summary: "안내",
      pastor: { name: "이름", title: "직급", greeting: "소개", educations: [], careers: [] },
      leaders: [],
    };
    client.default.get = async () => ({ data: { success: true, data: content } });
    assert.deepEqual(await api.peopleApi.getPeopleContent(), content);
    client.default.get = async () => ({ data: { success: true, data: null } });
    assert.equal(await api.peopleApi.getPeopleContent(), null);
    client.default.get = async () => ({ data: { success: false, message: "조회 실패" } });
    await assert.rejects(api.peopleApi.getPeopleContent(), /조회 실패/);
    client.default.get = async () => ({ data: { success: true, data: {} } });
    await assert.rejects(api.peopleApi.getPeopleContent(), /응답 형식/);
    client.default.get = async () => ({ data: { success: true, data: { ...content, leaders: [{}] } } });
    await assert.rejects(api.peopleApi.getPeopleContent(), /응답 형식/);
  } finally {
    client.default.get = originalGet;
  }
});
