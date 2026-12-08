import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { fileURLToPath } from "node:url";
import { chromium, expect } from "@playwright/test";
import { createServer } from "vite";

let server;
let browser;
let baseURL;

before(async () => {
  server = await createServer({
    root: fileURLToPath(new URL("..", import.meta.url)),
    server: { host: "127.0.0.1", port: 0, open: false },
    plugins: [{
      name: "pastor-hook-test",
      resolveId(id) {
        if (id === "virtual:pastor-hook-test") return "\0virtual:pastor-hook-test";
      },
      load(id) {
        if (id !== "\0virtual:pastor-hook-test") return;
        return `
          import React from "react";
          import { createRoot } from "react-dom/client";
          import { usePastorProfile } from "/src/official/about/pastor/pastorHook.ts";
          function Harness() {
            window.pastorHookTest = usePastorProfile();
            return null;
          }
          const container = document.createElement("div");
          document.body.appendChild(container);
          createRoot(container).render(React.createElement(Harness));
        `;
      },
    }],
  });
  await server.listen();
  baseURL = server.resolvedUrls.local[0];
  browser = await chromium.launch();
});

after(async () => {
  await browser?.close();
  await server?.close();
});

async function setup(profile) {
  const context = await browser.newContext();
  await context.addInitScript(() => {
    sessionStorage.setItem("authStore", JSON.stringify({
      isAuthenticated: true,
      user: {
        name: "Test",
        permissions: {
          PROGRAM_HOME: { canRead: true, canWrite: true, canUpdate: true, canDelete: true },
        },
      },
      token: null,
    }));
  });
  const state = {
    profile, requests: [], failGets: false, failNextGets: 0, failNextSaves: 0, failNextDeletes: 0,
    getGate: null, firstGetGate: null, getCount: 0, getGates: new Map(),
    responseOverrides: new Map(), emptyHttpFailurePaths: new Set(),
    permissionActions: ["READ", "CREATE", "UPDATE", "DELETE"], permissionFailure: false,
    permissionGate: null, permissionRequests: 0,
  };
  await context.route(/\/api\//, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    if (state.emptyHttpFailurePaths.has(path)) {
      return route.fulfill({ status: 503, json: { success: false, statusCode: 503 } });
    }
    if (state.responseOverrides.has(path)) {
      return route.fulfill({ json: state.responseOverrides.get(path) });
    }
    if (path === "/api/auth/permissions/programs/PROGRAM_PASTOR") {
      state.permissionRequests++;
      const actions = [...state.permissionActions];
      const gate = state.permissionGate;
      if (gate) await gate;
      if (state.permissionFailure) {
        return route.fulfill({ status: 503, json: { success: false, statusCode: 503, message: "권한 조회 실패" } });
      }
      return route.fulfill({ json: { success: true, statusCode: 200, data: {
        programId: "PROGRAM_PASTOR", actions,
      } } });
    }
    if (path === "/api/official/about/pastor/getInfo") {
      const getNumber = ++state.getCount;
      if (getNumber === 1 && state.firstGetGate) {
        await state.firstGetGate;
        return route.fulfill({ status: 503, json: { success: false, message: "이전 조회 실패", statusCode: 503 } });
      }
      const gate = state.getGates.get(getNumber);
      if (gate) await gate;
      if (state.getGate) await state.getGate;
      if (state.failGets || state.failNextGets > 0) {
        if (state.failNextGets > 0) state.failNextGets--;
        return route.fulfill({ status: 503, json: { success: false, message: "조회 실패", statusCode: 503 } });
      }
      return route.fulfill({ json: { success: true, data: state.profile, statusCode: 200 } });
    }
    if (path.startsWith("/api/official/about/pastor/set")) {
      if (state.failNextSaves > 0) {
        state.failNextSaves--;
        return route.fulfill({ status: 503, json: { success: false, message: "저장 실패", statusCode: 503 } });
      }
      const body = request.postDataBuffer().toString("utf8");
      const json = body.match(/Content-Type: application\/json\r\n\r\n([^\r\n]+)/);
      assert.ok(json, "Multipart request must include the JSON request part");
      const payload = JSON.parse(json[1]);
      state.requests.push({ payload, body });
      state.profile = { ...state.profile, ...payload };
      return route.fulfill({ json: { success: true, data: null, statusCode: 200 } });
    }
    if (path === "/api/official/about/pastor/delRemove") {
      if (state.failNextDeletes > 0) {
        state.failNextDeletes--;
        return route.fulfill({ status: 503, json: { success: false, message: "삭제 실패", statusCode: 503 } });
      }
      state.profile = null;
      return route.fulfill({ json: { success: true, data: null, statusCode: 200 } });
    }
    return route.fulfill({ json: { success: true, data: [], statusCode: 200 } });
  });
  const page = await context.newPage();
  return { context, page, state };
}

test("live permission overrides cached login grants and separates create from update", async () => {
  const { context, page, state } = await setup({ introduction: "Existing", displayMode: "split-editor-image" });
  state.permissionActions = ["READ", "CREATE"];
  try {
    await page.goto(`${baseURL}about/pastor`);
    await expect(page.getByText("Existing", { exact: true })).toBeVisible();
    await expect.poll(() => state.permissionRequests).toBeGreaterThanOrEqual(1);
    await expect(page.getByRole("button", { name: "편집", exact: true })).toHaveCount(0);
    state.permissionActions = ["UPDATE"];
    await page.reload();
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: "삭제", exact: true })).toHaveCount(0);
  } finally {
    await context.close();
  }
});

test("permission lookup errors deny editing and expose retry", async () => {
  const { context, page, state } = await setup(null);
  state.permissionFailure = true;
  try {
    await page.goto(`${baseURL}about/pastor`);
    await expect(page.getByRole("alert")).toContainText("권한 조회 실패");
    await expect(page.getByRole("button", { name: "편집", exact: true })).toHaveCount(0);
    state.permissionFailure = false;
    await page.getByRole("button", { name: "다시 시도", exact: true }).click();
    await expect(page.getByRole("button", { name: "편집", exact: true })).toBeEnabled();
  } finally {
    await context.close();
  }
});

test("a previous account's delayed permission response cannot grant the next account access", async () => {
  const { context, page, state } = await setup(null);
  let release;
  state.permissionGate = new Promise((resolve) => { release = resolve; });
  try {
    await page.goto(`${baseURL}about/pastor`);
    await expect.poll(() => state.permissionRequests).toBeGreaterThanOrEqual(1);
    await expect(page.getByRole("button", { name: "편집", exact: true })).toHaveCount(0);
    const previousRequests = state.permissionRequests;
    state.permissionActions = [];
    state.permissionGate = null;
    await page.evaluate(async () => {
      const { useAuthStore } = await import("/src/common/auth/authStore.ts");
      useAuthStore.getState().setAuth({ userId: "another" });
    });
    await expect.poll(() => state.permissionRequests).toBeGreaterThan(previousRequests);
    const delayedResponse = page.waitForResponse((response) =>
      response.url().endsWith("/api/auth/permissions/programs/PROGRAM_PASTOR"));
    release();
    await (await delayedResponse).finished();
    await expect(page.getByRole("button", { name: "편집", exact: true })).toHaveCount(0);
  } finally {
    release();
    await context.close();
  }
});

test("unsuccessful or malformed lookup responses remain errors rather than an empty profile", async () => {
  const { context, page, state } = await setup(null);
  const path = "/api/official/about/pastor/getInfo";
  state.responseOverrides.set(path, { success: false, message: "조회 응답 실패", statusCode: 400 });
  try {
    await page.goto(`${baseURL}about/pastor`);
    const edit = page.getByRole("button", { name: "편집", exact: true });
    await expect(page.getByRole("alert")).toContainText("조회 응답 실패");
    await expect(edit).toBeDisabled();
    state.responseOverrides.set(path, { data: null });
    await page.getByRole("button", { name: "다시 시도" }).click();
    await expect(page.getByRole("alert")).toContainText("조회 중 오류가 발생했습니다.");
    await expect(edit).toBeDisabled();
    state.responseOverrides.delete(path);
    state.emptyHttpFailurePaths.add(path);
    await Promise.all([
      page.waitForResponse((response) => response.url().endsWith(path) && response.status() === 503),
      page.getByRole("button", { name: "다시 시도" }).click(),
    ]);
    await expect(page.getByRole("alert")).toContainText("조회 중 오류가 발생했습니다.");
    await expect(edit).toBeDisabled();
    state.emptyHttpFailurePaths.delete(path);
    await page.getByRole("button", { name: "다시 시도" }).click();
    await expect(edit).toBeEnabled();
    await expect(page.getByText("담임목사 소개문이 아직 등록되지 않았습니다.")).toBeVisible();
  } finally {
    await context.close();
  }
});

for (const existing of [false, true]) {
  test(`unsuccessful ${existing ? "update" : "create"} response preserves the form and does not report success`, async () => {
    const { context, page, state } = await setup(existing ? {
      tenantId: 1, branchId: 1, corpName: "Church", businessRegistrationNumber: "123",
      chiefName: "Pastor", introduction: "<p>Original</p>", displayMode: "split-editor-image",
      fileList: [],
    } : null);
    const path = existing ? "/api/official/about/pastor/setUpdate" : "/api/official/about/pastor/setCreate";
    try {
      await page.goto(`${baseURL}about/pastor`);
      await page.getByRole("button", { name: "편집", exact: true }).click();
      const editor = page.locator(".tiptap[contenteditable=true]");
      await editor.fill("Unsaved content");
      if (!existing) {
        await page.locator("input[type=file]").last().setInputFiles({
          name: "new-profile.png", mimeType: "image/png", buffer: Buffer.from("image"),
        });
      }
      state.responseOverrides.set(path, { success: false, message: "저장 응답 실패", statusCode: 400 });
      await page.getByRole("button", { name: "저장", exact: true }).click();
      await expect(page.getByText("저장 응답 실패")).toBeVisible();
      await expect(editor).toContainText("Unsaved content");
      await expect(page.getByText("담임목사 정보를 저장했습니다.")).toHaveCount(0);
      state.responseOverrides.set(path, { success: false, statusCode: 400 });
      await page.getByRole("button", { name: "저장", exact: true }).click();
      await expect(page.getByText("저장 중 오류가 발생했습니다.")).toBeVisible();
      await expect(editor).toContainText("Unsaved content");
      state.responseOverrides.delete(path);
      state.emptyHttpFailurePaths.add(path);
      await Promise.all([
        page.waitForResponse((response) => response.url().endsWith(path) && response.status() === 503),
        page.getByRole("button", { name: "저장", exact: true }).click(),
      ]);
      await expect(page.getByRole("button", { name: "저장", exact: true })).toBeEnabled();
      await expect(page.getByText("저장 중 오류가 발생했습니다.")).toBeVisible();
      await expect(editor).toContainText("Unsaved content");
      state.emptyHttpFailurePaths.delete(path);
      await page.getByRole("button", { name: "저장", exact: true }).click();
      await expect(page.getByText("담임목사 정보를 저장했습니다.")).toBeVisible();
      assert.equal(state.requests.length, 1);
      if (!existing) assert.match(state.requests[0].body, /new-profile\.png/);
    } finally {
      await context.close();
    }
  });
}

test("unsuccessful delete response preserves the profile and does not report success", async () => {
  const { context, page, state } = await setup({
    tenantId: 1, branchId: 1, corpName: "Church", businessRegistrationNumber: "123",
    chiefName: "Pastor", introduction: "<p>Original</p>", displayMode: "split-editor-image",
    fileList: [],
  });
  const path = "/api/official/about/pastor/delRemove";
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    state.responseOverrides.set(path, { success: false, message: "삭제 응답 실패", statusCode: 400 });
    page.once("dialog", (dialog) => dialog.accept());
    await page.getByRole("button", { name: "삭제", exact: true }).click();
    await expect(page.getByText("삭제 응답 실패")).toBeVisible();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeVisible();
    await expect(page.getByText("담임목사 정보를 삭제했습니다.")).toHaveCount(0);
    state.responseOverrides.set(path, { success: false, statusCode: 400 });
    page.once("dialog", (dialog) => dialog.accept());
    await page.getByRole("button", { name: "삭제", exact: true }).click();
    await expect(page.getByText("삭제 중 오류가 발생했습니다.")).toBeVisible();
    state.responseOverrides.delete(path);
    state.emptyHttpFailurePaths.add(path);
    page.once("dialog", (dialog) => dialog.accept());
    await Promise.all([
      page.waitForResponse((response) => response.url().endsWith(path) && response.status() === 503),
      page.getByRole("button", { name: "삭제", exact: true }).click(),
    ]);
    await expect(page.getByRole("button", { name: "삭제", exact: true })).toBeEnabled();
    await expect(page.getByText("삭제 중 오류가 발생했습니다.")).toBeVisible();
    state.emptyHttpFailurePaths.delete(path);
    page.once("dialog", (dialog) => dialog.accept());
    await page.getByRole("button", { name: "삭제", exact: true }).click();
    await expect(page.getByText("담임목사 정보를 삭제했습니다.")).toBeVisible();
  } finally {
    await context.close();
  }
});

test("an older failed lookup cannot overwrite a newer successful lookup", async () => {
  const { context, page, state } = await setup(null);
  let releaseFirstLookup;
  state.firstGetGate = new Promise((resolve) => { releaseFirstLookup = resolve; });
  try {
    await page.goto(`${baseURL}about/pastor`);
    const edit = page.getByRole("button", { name: "편집", exact: true });
    await expect(edit).toBeEnabled();
    const oldResponse = page.waitForResponse((response) =>
      response.url().includes("/official/about/pastor/getInfo") && response.status() === 503
    );
    releaseFirstLookup();
    await oldResponse;
    await expect(page.getByRole("alert")).toHaveCount(0);
    await expect(edit).toBeEnabled();
  } finally {
    releaseFirstLookup();
    await context.close();
  }
});

for (const { newerFinishesFirst, newerFails } of [
  { newerFinishesFirst: false, newerFails: false },
  { newerFinishesFirst: true, newerFails: false },
  { newerFinishesFirst: false, newerFails: true },
]) {
  test(`superseded save refresh preserves the newest lookup (${newerFinishesFirst ? "newer" : "older"} finishes first, newest ${newerFails ? "fails" : "succeeds"})`, async () => {
    const { context, page, state } = await setup(null);
    let releaseOlder = () => {};
    let releaseNewer = () => {};
    try {
      await page.goto(`${baseURL}about/pastor`);
      await expect(page.getByRole("button", { name: "편집", exact: true })).toBeEnabled();
      await page.evaluate(() => import("/@id/__x00__virtual:pastor-hook-test"));
      await expect.poll(() => page.evaluate(() => Boolean(window.pastorHookTest))).toBe(true);
      await page.evaluate(() => { void window.pastorHookTest.loadProfile(); });
      await expect.poll(() => page.evaluate(() => window.pastorHookTest.isProfileReady)).toBe(true);

      const olderId = state.getCount + 1;
      const newerId = olderId + 1;
      state.getGates.set(olderId, new Promise((resolve) => { releaseOlder = resolve; }));
      state.getGates.set(newerId, new Promise((resolve) => { releaseNewer = resolve; }));
      await page.evaluate(() => {
        void window.pastorHookTest.saveProfile({
          corpName: "Church", businessRegistrationNumber: "123", chiefName: "Pastor",
          introduction: "Saved", displayMode: "split-editor-image",
        });
      });
      await expect.poll(() => state.getCount).toBe(olderId);
      await page.evaluate(() => { void window.pastorHookTest.loadProfile(); });
      await expect.poll(() => state.getCount).toBe(newerId);

      if (newerFinishesFirst) {
        releaseNewer();
        await expect.poll(() => page.evaluate(() => window.pastorHookTest.isProfileReady)).toBe(true);
        releaseOlder();
      } else {
        releaseOlder();
        await expect.poll(() => page.evaluate(() => window.pastorHookTest.successMessage)).toBe("담임목사 정보를 저장했습니다.");
        assert.equal(await page.evaluate(() => window.pastorHookTest.loading), true);
        assert.equal(await page.evaluate(() => window.pastorHookTest.isProfileReady), false);
        if (newerFails) state.failNextGets = 1;
        releaseNewer();
      }

      await expect.poll(() => page.evaluate(() => window.pastorHookTest.loading)).toBe(false);
      if (newerFails) {
        assert.equal(await page.evaluate(() => window.pastorHookTest.loadError), "조회 실패");
        assert.equal(await page.evaluate(() => window.pastorHookTest.isProfileReady), false);
      } else {
        assert.equal(await page.evaluate(() => window.pastorHookTest.loadError), null);
        assert.equal(await page.evaluate(() => window.pastorHookTest.info?.introduction), "Saved");
      }
      assert.equal(await page.evaluate(() => window.pastorHookTest.successMessage), "담임목사 정보를 저장했습니다.");
    } finally {
      releaseOlder();
      releaseNewer();
      await context.close();
    }
  });
}

test("loading and failed lookup do not allow editing until retry succeeds", async () => {
  const { context, page, state } = await setup(null);
  let releaseLookup;
  state.getGate = new Promise((resolve) => { releaseLookup = resolve; });
  state.failGets = true;
  try {
    await page.goto(`${baseURL}about/pastor`);
    const edit = page.getByRole("button", { name: "편집", exact: true });
    await expect(edit).toBeDisabled();
    await expect(page.getByText("담임목사 정보를 불러오는 중...")).toBeVisible();
    releaseLookup();
    await expect(page.getByRole("alert")).toContainText("조회 실패");
    await expect(edit).toBeDisabled();
    await expect(page.getByText("담임목사 소개문이 아직 등록되지 않았습니다.")).toHaveCount(0);
    state.failGets = false;
    await page.getByRole("button", { name: "다시 시도" }).click();
    await expect(edit).toBeEnabled();
    await expect(page.getByText("담임목사 소개문이 아직 등록되지 않았습니다.")).toBeVisible();
  } finally {
    releaseLookup();
    await context.close();
  }
});

for (const existing of [false, true]) {
  test(`saved ${existing ? "update" : "creation"} with failed refresh is not saved twice`, async () => {
    const { context, page, state } = await setup(existing ? {
      tenantId: 1, branchId: 1, corpName: "Church", businessRegistrationNumber: "123",
      chiefName: "Pastor", introduction: "<p>Original</p>", displayMode: "split-editor-image",
      fileList: [],
    } : null);
    try {
      await page.goto(`${baseURL}about/pastor`);
      await page.getByRole("button", { name: "편집", exact: true }).click();
      await page.locator(".tiptap[contenteditable=true]").fill("Saved introduction");
      state.failNextGets = 1;
      await page.getByRole("button", { name: "저장", exact: true }).click();
      await expect(page.getByRole("alert")).toContainText("저장은 완료됐지만");
      await expect(page.getByRole("button", { name: "편집", exact: true })).toBeDisabled();
      assert.equal(state.requests.length, 1);
      await page.getByRole("button", { name: "다시 시도" }).click();
      await expect(page.getByText("Saved introduction")).toBeVisible();
      await expect(page.getByRole("button", { name: "편집", exact: true })).toBeEnabled();
      assert.equal(state.requests.length, 1);
    } finally {
      await context.close();
    }
  });
}

test("failed save keeps the edited form available for retry", async () => {
  const { context, page, state } = await setup(null);
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    const editor = page.locator(".tiptap[contenteditable=true]");
    await editor.fill("Unsaved introduction");
    state.failNextSaves = 1;
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("저장 실패")).toBeVisible();
    await expect(editor).toContainText("Unsaved introduction");
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(1);
    assert.match(state.requests[0].payload.introduction, /Unsaved introduction/);
    await expect(page.getByText("담임목사 정보를 저장했습니다.")).toBeVisible();
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await expect(page.getByText("담임목사 정보를 저장했습니다.")).toHaveCount(0);
  } finally {
    await context.close();
  }
});

for (const validateBeforeCancel of [false, true]) {
  test(`old save errors are cleared ${validateBeforeCancel ? "before validation" : "on cancel"}`, async () => {
    const { context, page, state } = await setup(null);
    try {
      await page.goto(`${baseURL}about/pastor`);
      await page.getByRole("button", { name: "편집", exact: true }).click();
      state.failNextSaves = 1;
      await page.getByRole("button", { name: "저장", exact: true }).click();
      await expect(page.getByText("저장 실패")).toBeVisible();
      if (validateBeforeCancel) {
        await page.getByRole("radio", { name: "통합 이미지형 노출 방식" }).check();
        await page.getByRole("button", { name: "저장", exact: true }).click();
        const validation = page.getByText("단일이미지 모드에서는 이미지를 1개 이상 등록해 주세요.");
        await expect(validation).toBeVisible();
        await expect(validation).toHaveClass(/bg-red-50/);
        await expect(page.getByText("저장 실패")).toHaveCount(0);
      }
      await page.getByRole("button", { name: "취소", exact: true }).click();
      await expect(page.getByText("저장 실패")).toHaveCount(0);
      await expect(page.getByText("단일이미지 모드에서는 이미지를 1개 이상 등록해 주세요.")).toHaveCount(0);
      await page.getByRole("button", { name: "편집", exact: true }).click();
      await expect(page.getByText("저장 실패")).toHaveCount(0);
    } finally {
      await context.close();
    }
  });
}

test("delete failure preserves editing and success shows the result", async () => {
  const { context, page, state } = await setup({
    tenantId: 1, branchId: 1, corpName: "Church", businessRegistrationNumber: "123",
    chiefName: "Pastor", introduction: "<p>Original</p>", displayMode: "split-editor-image",
    fileList: [],
  });
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    state.failNextDeletes = 1;
    page.once("dialog", (dialog) => dialog.accept());
    await page.getByRole("button", { name: "삭제", exact: true }).click();
    await expect(page.getByText("삭제 실패")).toBeVisible();
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeVisible();
    page.once("dialog", (dialog) => dialog.accept());
    await page.getByRole("button", { name: "삭제", exact: true }).click();
    await expect(page.getByText("담임목사 정보를 삭제했습니다.")).toBeVisible();
    await expect(page.getByRole("button", { name: "편집", exact: true })).toBeEnabled();
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await expect(page.getByText("담임목사 정보를 삭제했습니다.")).toHaveCount(0);
  } finally {
    await context.close();
  }
});

test("saving preserves default fields and requires an image in single-image mode", async () => {
  const { context, page, state } = await setup({
    tenantId: 1, branchId: 1, corpName: " ", businessRegistrationNumber: "",
    chiefName: "", introduction: "", displayMode: "split-editor-image", fileList: [],
  });
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await page.getByRole("radio", { name: "통합 이미지형 노출 방식" }).check();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("단일이미지 모드에서는 이미지를 1개 이상 등록해 주세요.")).toBeVisible();
    assert.equal(state.requests.length, 0);
    await page.getByRole("radio", { name: "분리 편집형 노출 방식" }).check();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(1);
    assert.equal(state.requests[0].payload.corpName, "기관정보");
    assert.equal(state.requests[0].payload.businessRegistrationNumber, "-");
    assert.equal(state.requests[0].payload.chiefName, "담임목사");
  } finally {
    await context.close();
  }
});

test("editing preserves hidden institution fields and sends attachment changes", async () => {
  const { context, page, state } = await setup({
    tenantId: 1, branchId: 1, corpName: "Original institution",
    businessRegistrationNumber: "123-45", chiefName: "Original chief",
    phoneNumber: "010-1234", postalCode: "12345",
    addressLine1: "Original address", addressLine2: "Original detail",
    introduction: "<p>Original</p>", displayMode: "split-editor-image",
    fileList: [{ fileId: 19, orgFileNm: "original.png", fileSize: 10 }],
  });
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await page.locator(".tiptap[contenteditable=true]").fill("Updated introduction");
    await page.getByTitle("삭제", { exact: true }).click();
    await page.locator("input[type=file]").last().setInputFiles({
      name: "replacement.png", mimeType: "image/png", buffer: Buffer.from("image"),
    });
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(1);
    const { payload, body } = state.requests[0];
    assert.deepEqual({
      corpName: payload.corpName,
      businessRegistrationNumber: payload.businessRegistrationNumber,
      chiefName: payload.chiefName,
      phoneNumber: payload.phoneNumber,
      postalCode: payload.postalCode,
      addressLine1: payload.addressLine1,
      addressLine2: payload.addressLine2,
    }, {
      corpName: "Original institution",
      businessRegistrationNumber: "123-45",
      chiefName: "Original chief",
      phoneNumber: "010-1234",
      postalCode: "12345",
      addressLine1: "Original address",
      addressLine2: "Original detail",
    });
    assert.match(payload.introduction, /Updated introduction/);
    assert.deepEqual(payload.deletedFileIds, [19]);
    assert.equal(payload.attachmentMaxFiles, 1);
    assert.match(body, /replacement\.png/);
  } finally {
    await context.close();
  }
});

test("cancel restores saved introduction and attachment state before the next save", async () => {
  const { context, page, state } = await setup({
    tenantId: 1, branchId: 1, corpName: "Church", businessRegistrationNumber: "123",
    chiefName: "Pastor", introduction: "<p>Original introduction</p>",
    displayMode: "split-editor-image",
    fileList: [{ fileId: 19, orgFileNm: "original.png", fileSize: 10 }],
  });
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    const editor = page.locator(".tiptap[contenteditable=true]");
    await expect(editor).toContainText("Original introduction");
    await editor.fill("Discarded introduction");
    await page.getByTitle("삭제", { exact: true }).click();
    await page.locator('input[type=file]').last().setInputFiles({
      name: "replacement.png", mimeType: "image/png", buffer: Buffer.from("image"),
    });
    await expect(page.getByText("replacement.png")).toBeVisible();
    await page.locator('button[data-action="cancel"]').click();
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await expect(editor).toContainText("Original introduction");
    await expect(page.getByText("original.png")).toBeVisible();
    await expect(page.getByText("replacement.png")).toHaveCount(0);
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(1);
    assert.equal(state.requests[0].payload.introduction, "<p>Original introduction</p>");
    assert.deepEqual(state.requests[0].payload.deletedFileIds, []);
    assert.doesNotMatch(state.requests[0].body, /replacement\.png/);

    await page.getByRole("button", { name: "편집", exact: true }).click();
    await page.getByRole("radio", { name: "통합 이미지형 노출 방식" }).check();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(2);
    assert.equal(state.requests[1].payload.displayMode, "single-image");
    await expect(page.getByAltText("목회자 소개 이미지")).toBeVisible();
    await page.reload();
    await expect(page.getByAltText("목회자 소개 이미지")).toBeVisible();
  } finally {
    await context.close();
  }
});

test("cancel restores an empty introduction when no profile exists", async () => {
  const { context, page, state } = await setup(null);
  try {
    await page.goto(`${baseURL}about/pastor`);
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await page.locator(".tiptap[contenteditable=true]").fill("Discarded introduction");
    await page.getByRole("button", { name: "취소", exact: true }).click();
    await page.getByRole("button", { name: "편집", exact: true }).click();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => state.requests.length).toBe(1);
    assert.doesNotMatch(state.requests[0].payload.introduction, /Discarded introduction/);
  } finally {
    await context.close();
  }
});
