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
  });
  await server.listen();
  baseURL = server.resolvedUrls.local[0];
  browser = await chromium.launch();
});

after(async () => {
  await browser?.close();
  await server?.close();
});

async function prepareSession(context) {
  await context.addInitScript(() => {
    sessionStorage.setItem("authStore", JSON.stringify({
      isAuthenticated: true,
      user: { name: "Test", permissions: {} },
      token: null,
    }));
  });
}

function otherApiResponse(path) {
  return path === "/api/auth/check"
    ? { authenticated: true, erpAllowed: false, communityAllowed: false, mypageAllowed: false, systemAllowed: false }
    : [];
}

test("세대별 탭에서 참고 과정과 이미지를 모바일에서도 표시한다", async () => {
  const context = await browser.newContext({ viewport: { width: 375, height: 812 } });
  let courseRequests = 0;
  try {
    await prepareSession(context);
    await context.route("**/api/**", (route) => {
      const path = new URL(route.request().url()).pathname;
      if (!path.startsWith("/api/")) return route.continue();
      if (path === "/api/official/training/course") courseRequests++;
      return route.fulfill({ json: { success: true, data: otherApiResponse(path), statusCode: 200 } });
    });
    const page = await context.newPage();
    await page.goto(`${baseURL}training/course`);

    await expect(page.getByRole("heading", { name: "성인 두날개 프로세스" })).toBeVisible();
    await expect(page.getByText("단계와 기간은", { exact: false })).toHaveCount(0);
    await expect(page.getByText("New Family Care")).toBeVisible();
    await expect(page.getByText("14주 동안 신앙의 기초와 제자의 삶을 배웁니다.")).toBeVisible();
    await expect(page.getByRole("heading", { name: "행복모임" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "리더캠프와 재생산" })).toBeVisible();
    await expect(page.getByText("기존 성인 양육 안내")).toHaveCount(0);
    const adultImage = page.locator('img[src$="course_01.jpg"]');
    await expect(adultImage).toBeVisible();
    assert.equal(await adultImage.evaluate((element) => element.complete && element.naturalWidth > 0), true);
    await page.getByRole("tab", { name: "청소년" }).click();
    await expect(page.getByText("단계와 기간은", { exact: false })).toHaveCount(0);
    await expect(page.getByRole("heading", { name: "청소년 두날개 프로세스" })).toBeVisible();
    await expect(page.getByText("Happy School")).toBeVisible();
    await expect(page.getByText("Skying School")).toBeVisible();
    const youthImage = page.locator('img[src$="course_02.jpg"]');
    await expect(youthImage).toBeVisible();
    assert.equal(await youthImage.evaluate((element) => element.complete && element.naturalWidth > 0), true);

    await page.getByRole("tab", { name: "청소년" }).press("ArrowRight");
    await expect(page.getByText("단계와 기간은", { exact: false })).toHaveCount(0);
    await expect(page.getByRole("tab", { name: "어린이" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText("Kids Happy Guide")).toBeVisible();
    await expect(page.getByText("Dream Kids School")).toBeVisible();
    for (const number of ["03", "04", "05"]) {
      const image = page.locator(`img[src$="course_${number}.jpg"]`);
      await expect(image).toBeVisible();
      assert.equal(await image.evaluate((element) => element.complete && element.naturalWidth > 0), true);
    }
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), true);
    assert.equal(courseRequests, 0);
  } finally {
    await context.close();
  }
});
