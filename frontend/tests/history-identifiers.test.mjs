import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createServer } from "vite";
import { chromium, expect } from "@playwright/test";

let server;
let cacheDir;
let model;
let api;
let client;

before(async () => {
  cacheDir = await mkdtemp(join(tmpdir(), "webproject-history-test-"));
  server = await createServer({
    cacheDir,
    server: { middlewareMode: true, hmr: false, watch: null },
    appType: "custom",
  });
  [model, api, client] = await Promise.all([
    server.ssrLoadModule("/src/official/about/history/historyModel.ts"),
    server.ssrLoadModule("/src/official/about/history/historyApi.ts"),
    server.ssrLoadModule("/src/common/api/api.client.ts"),
  ]);
});

after(async () => {
  await server?.close();
  if (cacheDir) await rm(cacheDir, { recursive: true });
});

test("편집 상태에 연도·사건 bigint 식별자와 첨부 참조를 보존한다", () => {
  const content = {
    timeline: [{
      historyId: "9223372036854775807",
      year: "2020",
      events: [{
        eventId: "9223372036854775806",
        date: "01.01",
        description: "Event",
        images: ["/legacy,a.png", "/api/common/files/00123/download"],
        imageIds: ["123"],
      }],
    }],
  };
  const state = model.toHistoryEditState(content);
  assert.equal(state.timeline[0].historyId, content.timeline[0].historyId);
  assert.equal(state.timeline[0].events[0].eventId, content.timeline[0].events[0].eventId);
  assert.deepEqual(state.timeline[0].events[0].images, ["/legacy,a.png", "123"]);
  assert.deepEqual(model.toHistoryEditState(null), { timeline: [], deletedFileIds: [] });
});

test("필수 체크 함수에서 저장 요청의 연도를 검증하고 입력값은 보존한다", () => {
  const item = (year) => ({ year, events: [] });
  for (const year of ["1900", "3000년", "2020년", "      2020"]) {
    assert.deepEqual(model.validateHistoryRequiredFields({ timeline: [item(year)] }), { timeline: [{}] }, year);
  }
  for (const year of ["", "   ", "1899", "3001", "20201", "202", "       2020"]) {
    assert.ok(model.validateHistoryRequiredFields({ timeline: [item(year)] }).timeline[0].year, year);
  }
  const request = { timeline: [item("2020"), item("2020년"), item("2021")], deletedFileIds: ["123"] };
  const original = structuredClone(request);
  const errors = model.validateHistoryRequiredFields(request).timeline;
  assert.match(errors[0].year, /중복/);
  assert.match(errors[1].year, /중복/);
  assert.deepEqual(errors[2], {});
  assert.deepEqual(request, original);
  assert.deepEqual(model.validateHistoryRequiredFields({ timeline: [] }), { timeline: [] });
});

test("조회 응답의 잘못된 식별자를 빈 데이터로 처리하지 않는다", async () => {
  const originalGet = client.default.get;
  try {
    const response = (historyId, eventId, imageIds) => ({
      data: { success: true, data: { timeline: [{ historyId, year: "2020", events: [{ eventId, date: "01.01", description: "Event", imageIds }] }] } },
    });

    client.default.get = async () => response("9223372036854775807", "9223372036854775806", ["123"]);
    assert.equal((await api.historyApi.getHistoryContent()).timeline[0].historyId, "9223372036854775807");
    client.default.get = async () => response("-9223372036854775808", undefined, ["00123"]);
    assert.equal((await api.historyApi.getHistoryContent()).timeline[0].historyId, "-9223372036854775808");
    for (const id of ["9223372036854775808", "1.5", Number.MAX_SAFE_INTEGER + 1]) {
      client.default.get = async () => response(id, "1", []);
      await assert.rejects(api.historyApi.getHistoryContent(), /연혁 응답 형식/);
    }
    client.default.get = async () => response("1", "1", ["invalid"]);
    await assert.rejects(api.historyApi.getHistoryContent(), /연혁 응답 형식/);
    client.default.get = async () => response("1", "9223372036854775808", []);
    await assert.rejects(api.historyApi.getHistoryContent(), /연혁 응답 형식/);
    client.default.get = async () => ({ data: { success: false, message: "조회 실패", data: null } });
    await assert.rejects(api.historyApi.getHistoryContent(), /조회 실패/);
  } finally {
    client.default.get = originalGet;
  }
});

test("조회 실패 시 저장을 막고 재조회하며 저장 실패에도 편집 내용을 유지한다", async () => {
  const uiCacheDir = await mkdtemp(join(tmpdir(), "webproject-history-ui-"));
  const uiServer = await createServer({
    cacheDir: uiCacheDir,
    server: { host: "127.0.0.1", port: 0, hmr: false },
  });
  let browser;
  try {
    await uiServer.listen();
    const address = uiServer.httpServer.address();
    assert.ok(address && typeof address !== "string");
    browser = await chromium.launch();
    const page = await browser.newPage();
    const pageErrors = [];
    page.on("pageerror", (error) => pageErrors.push(error.message));
    page.on("console", (message) => { if (message.type() === "error") pageErrors.push(message.text()); });
    page.on("requestfailed", (request) => pageErrors.push(`${request.url()}: ${request.failure()?.errorText}`));
    let badRead = true;
    let savedRequest;
    await page.route((url) => url.pathname.startsWith("/api/"), async (route) => {
      const request = route.request();
      const path = new URL(request.url()).pathname;
      if (path === "/api/auth/permissions/programs/PROGRAM_HISTORY") {
        return route.fulfill({ json: { success: true, statusCode: 200, data: {
          programId: "PROGRAM_HISTORY", actions: ["READ", "UPDATE", "DELETE"],
        } } });
      }
      if (path === "/api/official/about/history/getInfo") {
        return route.fulfill({ json: { success: true, statusCode: 200, data: {
          timeline: [{ historyId: badRead ? "bad-id" : "9223372036854775807", year: "2020",
            events: [{ eventId: "9223372036854775806", date: "01.01", description: "Original", images: [], imageIds: ["9007199254740993"] }] }],
        } } });
      }
      if (path === "/api/official/about/history/setUpdate") {
        savedRequest = request.postDataJSON();
        return route.fulfill({ json: { success: false, message: "저장 실패" } });
      }
      if (path === "/api/auth/csrf") return route.fulfill({ json: { success: true, data: { token: "test" } } });
      return route.fulfill({ json: { success: true, data: [] } });
    });

    await page.goto(`http://127.0.0.1:${address.port}/tests/history-identifiers-fixture.html`);
    try {
      await expect(page.getByText("연혁 응답 형식이 올바르지 않습니다.")).toBeVisible({ timeout: 15000 });
    } catch (error) {
      throw new Error(`History fixture failed: ${pageErrors.join("; ")}; ${await page.locator("body").innerText()}`, { cause: error });
    }
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeDisabled();
    badRead = false;
    await page.getByRole("button", { name: "다시 불러오기" }).click();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeEnabled();
    const yearInput = page.getByRole("textbox", { name: "연도 1", exact: true });
    await yearInput.fill("1899");
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("연도를 1900~3000 범위로 입력해 주세요.")).toBeVisible();
    await expect(yearInput).toHaveAttribute("aria-invalid", "true");
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeEnabled();
    assert.equal(savedRequest, undefined);
    await yearInput.fill("2020년");
    await expect(yearInput).toHaveAttribute("aria-invalid", "false");
    await page.getByRole("button", { name: "+ 연도 추가", exact: true }).click();
    const secondYearInput = page.getByRole("textbox", { name: "연도 2", exact: true });
    await secondYearInput.fill("2020");
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("같은 연도를 중복해서 입력할 수 없습니다.")).toHaveCount(2);
    await expect(yearInput).toHaveAttribute("aria-invalid", "true");
    await expect(secondYearInput).toHaveAttribute("aria-invalid", "true");
    assert.equal(savedRequest, undefined);
    await page.getByRole("button", { name: "연도 삭제", exact: true }).last().click();
    await expect(yearInput).toHaveAttribute("aria-invalid", "false");
    await expect(page.getByText("같은 연도를 중복해서 입력할 수 없습니다.")).toHaveCount(0);
    await page.getByRole("button", { name: "연도 1", exact: true }).click();
    await page.getByPlaceholder("이벤트 내용").fill("Edited");
    await page.getByRole("button", { name: "이미지 삭제" }).click();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("저장 실패")).toBeVisible();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeDisabled();
    await expect(page.getByPlaceholder("이벤트 내용")).toHaveValue("Edited");
    assert.equal(savedRequest.timeline[0].historyId, "9223372036854775807");
    assert.equal(savedRequest.timeline[0].year, "2020년");
    assert.equal(savedRequest.timeline[0].events[0].eventId, "9223372036854775806");
    assert.deepEqual(savedRequest.deletedFileIds, ["9007199254740993"]);
    await page.getByRole("button", { name: "다시 불러오기" }).click();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeEnabled();
  } finally {
    await browser?.close();
    await uiServer.close();
    await rm(uiCacheDir, { recursive: true });
  }
});
