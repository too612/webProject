import { after, before, test } from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { chromium, expect } from "@playwright/test";
import { createServer } from "vite";

let server;
let browser;
let baseURL;
let cacheDir;

before(async () => {
  cacheDir = await mkdtemp(join(tmpdir(), "nextgen-vite-"));
  server = await createServer({
    root: fileURLToPath(new URL("..", import.meta.url)),
    cacheDir,
    server: { host: "127.0.0.1", port: 0, open: false },
  });
  await server.listen();
  baseURL = server.resolvedUrls.local[0];
  browser = await chromium.launch();
});

after(async () => {
  await browser?.close();
  await server?.close();
  if (cacheDir) await rm(cacheDir, { recursive: true, force: true });
});

for (const [pageName, departmentName] of [["school", "어린이공동체"], ["youth", "청소년공동체"]]) {
  for (const width of [320, 1280]) {
  test(`${pageName} ${width}px: 부서 정보와 모바일 표시, 오류 재시도`, async () => {
    const context = await browser.newContext({ viewport: { width, height: 900 } });
    try {
      let shouldSucceed = false;
      let payload = { departmentName, leaderName: "부서 책임자", studentCount: 7 };
      await context.route("**/api/**", (route) => {
        const path = new URL(route.request().url()).pathname;
        if (!path.startsWith("/api/")) return route.continue();
        let data = [];
        let success = true;
        if (path === "/api/auth/check") {
          data = { authenticated: false };
        } else if (path === `/api/official/nextgen/${pageName}/department`) {
          success = shouldSucceed;
          data = success ? payload : null;
        }
        return route.fulfill({ json: { success, data, message: success ? "OK" : "조회 실패", statusCode: success ? 200 : 500 } });
      });
      const page = await context.newPage();
      await page.goto(`${baseURL}nextgen/${pageName}`);
      await expect(page.getByRole("alert").filter({ hasText: "조회 실패" })).toBeVisible();
      shouldSucceed = true;
      await page.getByRole("alert").filter({ hasText: "조회 실패" }).getByRole("button", { name: "다시 시도" }).click();
      await expect(page.getByText(departmentName, { exact: true })).toBeVisible();
      await expect(page.getByText("부서 책임자", { exact: true })).toBeVisible();
      await expect(page.getByText("7명", { exact: true })).toBeVisible();
      await expect(page.getByText("학생", { exact: true })).toBeVisible();
      await expect(page.getByText("팀장", { exact: true })).toHaveCount(0);
      await expect(page.getByText("부팀장", { exact: true })).toHaveCount(0);
      await expect(page.getByText("교사", { exact: true })).toHaveCount(0);
      const introLabel = pageName === "school" ? "주일학교 소개" : "중고등부 청년부 소개";
      const introHeading = page.getByRole("heading", { name: introLabel, exact: true });
      await expect(introHeading).toBeVisible();
      const overview = page.getByRole("region", { name: "예배 및 공동체 정보" });
      assert.equal(await overview.evaluate((element) => element.scrollWidth <= element.clientWidth), true);
      const worshipBox = await page.getByRole("heading", { name: "예배 안내", exact: true }).boundingBox();
      const introBox = await introHeading.boundingBox();
      if (width === 320) {
        assert.ok(introBox.y > worshipBox.y);
      } else {
        assert.ok(Math.abs(introBox.y - worshipBox.y) < 2);
      }
      await expect(page.getByText("학생 수는 부서장을 제외한 해당 부서 직접 소속 미삭제 인력 수입니다. 학생 여부와 재직 상태는 구분하지 않습니다.")).toBeVisible();
      await expect(page.getByText("기존 안내입니다. 최신 예배 시간과 장소는 교회에 확인해 주세요.")).toBeVisible();
      await expect(page.getByText("기존 교육지침입니다. 최신 내용은 교회에 확인해 주세요.")).toBeVisible();
      const guideline = page.getByRole("heading", { name: /2026년 .* 교육지침/ });
      assert.equal(await introHeading.evaluate((element, other) =>
        Boolean(element.compareDocumentPosition(other) & Node.DOCUMENT_POSITION_FOLLOWING),
      await guideline.elementHandle()), true);
      const main = page.locator("main");
      await expect(main.getByRole("link", { name: "인스타그램", exact: true })).toHaveCount(0);
      await expect(main.getByRole("link", { name: "유튜브", exact: true })).toHaveCount(0);
      const headerTitle = page.getByRole("heading", { name: pageName === "school" ? "주일학교" : "중고등부/청년부", level: 3, exact: true });
      assert.equal(await headerTitle.evaluate((element) => {
        const title = element.getBoundingClientRect();
        const container = element.parentElement.getBoundingClientRect();
        return element.scrollWidth <= element.clientWidth
          && title.left >= container.left && title.right <= container.right
          && title.top >= container.top && title.bottom <= container.bottom;
      }), true);
      payload = { departmentName, leaderName: null, studentCount: 0 };
      await page.reload();
      await expect(page.getByText("미등록", { exact: true })).toBeVisible();
      await expect(page.getByText("0명", { exact: true })).toBeVisible();
      payload = null;
      await page.reload();
      await expect(page.getByText("등록된 부서 정보가 없습니다.", { exact: true })).toBeVisible();
    } finally {
      await context.close();
    }
  });
  }
}
