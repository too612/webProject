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
  });
  await server.listen();
  baseURL = server.resolvedUrls.local[0];
  browser = await chromium.launch();
});

after(async () => {
  await browser?.close();
  await server?.close();
});

async function setup(actions) {
  const context = await browser.newContext();
  await context.addInitScript(() => {
    sessionStorage.setItem("authStore", JSON.stringify({
      isAuthenticated: true, user: { userId: "test" }, token: null,
    }));
  });
  await context.route(/\/api\//, async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    let data = [];
    if (path.startsWith("/api/auth/permissions/programs/")) {
      const programId = path.split("/").at(-1);
      data = { programId, actions: actions[programId] ?? [] };
    } else if (path === "/api/auth/check") {
      data = { authenticated: true, erpAllowed: false, communityAllowed: false, mypageAllowed: false, systemAllowed: false };
    } else if (path === "/api/common/article") {
      data = { content: [], totalElements: 0, totalPages: 0, number: 0, size: 10 };
    } else if (path === "/api/common/article/1") {
      data = { articleId: 1, title: "Test post", menuKey: "PINNABLE", templateCode: "PINNABLE" };
    } else if (path === "/api/common/article/1/prev-next") {
      data = { prevId: null, nextId: null, prevTitle: null, nextTitle: null };
    } else if (path === "/api/official/news/eventcalendar/getCategoryList") {
      data = [{ code: "TEST", codeName: "Test category", color: "indigo" }];
    } else if (path === "/api/official/news/eventcalendar/getList") {
      const start = new Date();
      start.setHours(12, 0, 0, 0);
      const end = new Date(start.getTime() + 60 * 60 * 1000);
      data = [{
        eventKey: "test", categoryCd: "TEST", categoryName: "Test category",
        title: "Test event", startDtm: start.toISOString(), endDtm: end.toISOString(),
        allDayYn: "N", colorCd: "indigo",
      }];
    }
    await route.fulfill({ json: { success: true, statusCode: 200, data } });
  });
  return { context, page: await context.newPage() };
}

test("게시판 쓰기는 CREATE를 요구하고 직접 수정 경로에는 UPDATE가 필요하다", async () => {
  for (const allowed of [false, true]) {
    const { context, page } = await setup({
      PROGRAM_NOTICE: allowed ? ["READ", "CREATE"] : ["READ"],
    });
    try {
      const response = page.waitForResponse((item) =>
        item.url().includes("/api/auth/permissions/programs/PROGRAM_NOTICE"));
      const listResponse = page.waitForResponse((item) =>
        new URL(item.url()).pathname === "/api/common/article");
      await page.goto(`${baseURL}news/notice`);
      await response;
      await listResponse;
      const write = page.getByRole("link", { name: "글쓰기" });
      if (allowed) await expect(write).toBeVisible();
      else await expect(write).toHaveCount(0);
      await page.setViewportSize({ width: 375, height: 800 });
      if (allowed) await expect(write).toBeVisible();
      else await expect(write).toHaveCount(0);
      await page.goto(`${baseURL}news/notice/write?rqstNo=1`);
      await expect(page.getByRole("alert")).toContainText("권한이 없습니다");
    } finally {
      await context.close();
    }
  }
});

test("게시글 상세는 UPDATE와 DELETE를 각각 확인한다", async () => {
  const { context, page } = await setup({ PROGRAM_NOTICE: ["READ", "UPDATE"] });
  try {
    await page.goto(`${baseURL}news/notice/view?rqstNo=1`);
    await expect(page.getByRole("button", { name: "수정", exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: "삭제", exact: true })).toHaveCount(0);
  } finally {
    await context.close();
  }
});

test("행사달력은 CREATE, UPDATE, DELETE 권한에 따라 각 버튼을 표시한다", async () => {
  for (const allowed of [false, true]) {
    const { context, page } = await setup({
      PROGRAM_EVENTCALENDAR: allowed ? ["READ", "CREATE", "UPDATE"] : ["READ"],
    });
    try {
      const response = page.waitForResponse((item) =>
        item.url().includes("/api/auth/permissions/programs/PROGRAM_EVENTCALENDAR"));
      await page.goto(`${baseURL}news/eventcalendar`);
      await response;
      const create = page.getByRole("button", { name: "새 일정" });
      if (allowed) await expect(create).toBeVisible();
      else await expect(create).toHaveCount(0);
      await page.getByRole("button", { name: /Test event/ }).first().click();
      const edit = page.getByRole("button", { name: "수정", exact: true });
      if (allowed) await expect(edit).toBeVisible();
      else await expect(edit).toHaveCount(0);
      await expect(page.getByRole("button", { name: "삭제", exact: true })).toHaveCount(0);
    } finally {
      await context.close();
    }
  }
});
