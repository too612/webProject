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

async function expectCenteredBelowNavigation(page, dialog) {
  await expect.poll(async () => {
    const box = await dialog.boundingBox();
    const header = await page.locator("header.header").boundingBox();
    if (!box || !header) return Number.POSITIVE_INFINITY;
    const viewport = page.viewportSize();
    return Math.abs(box.y + box.height / 2 - (viewport.height + header.y + header.height) / 2);
  }).toBeLessThan(2);
  const box = await dialog.boundingBox();
  const header = await page.locator("header.header").boundingBox();
  const viewport = page.viewportSize();
  assert.ok(box.y >= header.y + header.height + 11, "Popup must clear the sticky navigation");
  assert.ok(box.y + box.height <= viewport.height - 11, "Popup must fit inside the viewport");
  assert.ok(box.x >= 11 && box.x + box.width <= viewport.width - 11, "Popup must not overflow horizontally");
  assert.ok(Math.abs(box.x + box.width / 2 - viewport.width / 2) < 2, "Popup must be horizontally centered");
  assert.equal(await dialog.getByRole("button", { name: "상세보기 닫기" }).evaluate((button) => {
    const rect = button.getBoundingClientRect();
    return button.contains(document.elementFromPoint(rect.x + rect.width / 2, rect.y + rect.height / 2));
  }), true, "Close button must be unobstructed");
}

async function expectGalleryWidthsAligned(gallery) {
  await expect.poll(() => gallery.evaluate((element) => {
    const photo = element.querySelector("img").getBoundingClientRect();
    const strip = element.querySelector('[role="group"]').getBoundingClientRect();
    const detail = element.nextElementSibling;
    const body = detail.getBoundingClientRect();
    const dialog = element.closest('[role="dialog"]');
    const scrollArea = element.closest(".overflow-y-auto");
    const spacing = getComputedStyle(scrollArea);
    const border = getComputedStyle(dialog);
    const expectedDialogWidth = photo.width
      + parseFloat(spacing.paddingLeft) + parseFloat(spacing.paddingRight)
      + parseFloat(border.borderLeftWidth) + parseFloat(border.borderRightWidth)
      + scrollArea.offsetWidth - scrollArea.clientWidth;
    const buttons = element.querySelectorAll('[role="group"] button');
    const first = buttons[0].getBoundingClientRect();
    const last = buttons[buttons.length - 1].getBoundingClientRect();
    return Math.max(
      Math.abs(photo.x - strip.x),
      Math.abs(photo.width - strip.width),
      Math.abs(photo.x - first.x),
      Math.abs(photo.right - last.right),
      Math.abs(photo.x - body.x),
      Math.abs(photo.width - body.width),
      detail.scrollWidth - detail.clientWidth,
      Math.abs(dialog.getBoundingClientRect().width - expectedDialogWidth),
    );
  })).toBeLessThan(1);
}

for (const width of [1280, 375]) {
  test(`섬기는공동체는 메뉴 제목·설명만 표시하고 부서 목록부터 렌더링한다 (${width}px)`, async () => {
    const context = await browser.newContext({ viewport: { width, height: 900 } });
    try {
      await context.addInitScript(() => {
        sessionStorage.setItem("authStore", JSON.stringify({
          isAuthenticated: true,
          user: { name: "Test", permissions: {} },
          token: null,
        }));
      });
      await context.route("**/api/**", (route) => {
        const path = new URL(route.request().url()).pathname;
        if (!path.startsWith("/api/")) return route.continue();
        let data = [];
        if (path === "/api/auth/check") {
          data = { authenticated: true, erpAllowed: false, communityAllowed: false, mypageAllowed: false, systemAllowed: false };
        } else if (path === "/api/menu/hierarchical") {
          data = [{
            menuId: "M_MAIN_03", menuName: "양육", path: "/training", level: 1, orderNo: 1,
            subMenus: [{
              menuId: "M_MAIN_03_02", parentId: "M_MAIN_03",
              menuName: "메뉴에서 지정한 공동체 제목",
              menuSummary: "메뉴에서 지정한 공동체 설명",
              path: "/training/servicegroup", level: 2, orderNo: 1,
            }],
          }];
        } else if (path === "/api/official/training/servicegroup") {
          data = {
            headline: "API에서 내려온 제목",
            summary: "각 부서는 예배와 운영, 봉사의 실무를 맡아 공동체가 안정적으로 사역할 수 있도록 섬기고 있습니다.",
            parentDepartmentName: "사역국조직",
            parentDepartmentDescription: "사역국조직 소개",
            parentDepartmentLeader: "상위 조직 책임자",
            parentDepartmentLeaderRole: "상위 조직 직책",
            groups: [
              {
                deptCode: "D000025", title: "전도국", description: "전도국 업무 소개",
                leaderName: "전도국 책임자", leaderRole: "국장",
                imageUrl: "/img/official/training/servicegroup/servicegroup_02.png",
                imageUrls: [
                  "/img/official/training/servicegroup/servicegroup_02.png",
                  "/img/official/training/servicegroup/servicegroup_03.png",
                  "/img/official/training/servicegroup/servicegroup_03.png",
                  "/img/official/training/servicegroup/servicegroup_01.png",
                  "/img/official/training/servicegroup/servicegroup_04.png",
                  "/img/official/training/servicegroup/servicegroup_05.png",
                  "/img/official/training/servicegroup/servicegroup_06.png",
                ],
                members: [
                  { name: "전도국 구성원", role: "팀원" },
                  ...Array.from({ length: 20 }, (_, index) => ({ name: `구성원 ${index + 1}`, role: "팀원" })),
                ],
              },
              {
                title: "새로운섬김국", description: "새로운섬김국 소개",
                leaderName: null, leaderRole: null, members: [],
              },
            ],
          };
        }
        return route.fulfill({ json: { success: true, data, statusCode: 200 } });
      });
      const page = await context.newPage();
      await page.goto(`${baseURL}training/servicegroup`);
      const content = page.locator(".content-area");
      await expect(content.getByRole("heading", { name: "메뉴에서 지정한 공동체 제목", exact: true })).toBeVisible();
      await expect(content.getByText("메뉴에서 지정한 공동체 설명", { exact: true })).toHaveCount(1);
      await expect(content.getByRole("heading", { name: "전도국", exact: true })).toBeVisible();
      await expect(content.getByText("API에서 내려온 제목", { exact: true })).toHaveCount(0);
      await expect(content.getByText("각 부서는 예배와 운영", { exact: false })).toHaveCount(0);
      await expect(content.getByText("사역국조직", { exact: true })).toHaveCount(0);
      await expect(content.getByText("사역국조직 소개", { exact: true })).toHaveCount(0);
      await expect(content.getByText("상위 조직 책임자", { exact: false })).toHaveCount(0);

      const openFirstGroup = content.getByRole("button", { name: "상세보기" }).first();
      await openFirstGroup.click();
      const dialog = page.getByRole("dialog");
      await expect(dialog.getByRole("heading", { name: "전도국", exact: true })).toBeVisible();
      await expect(dialog.getByText("전도국 책임자", { exact: false })).toBeVisible();
      await expect(dialog.getByText("전도국 업무 소개", { exact: true })).toBeVisible();
      await expect(dialog.getByText("전도국 구성원", { exact: false })).toBeVisible();
      await expect(dialog.getByRole("heading", { name: "이런 섬김을 함께해요" })).toBeVisible();
      await expect(dialog.getByText("이웃과 관계를 맺고 복음 나눔 준비하기", { exact: true })).toBeVisible();
      await expect(dialog.getByText("활동·참여 내용은 부서 성격에 맞춘 일반 안내입니다.", { exact: false })).toHaveCount(0);
      await expect(dialog.getByText("실제 운영 역할·일정·장소는", { exact: false })).toHaveCount(0);
      const gallery = dialog.getByRole("region", { name: "전도국 사진 갤러리", exact: true });
      const preview = gallery.getByRole("img", { name: "전도국 대표 이미지", exact: true });
      const thumbnails = gallery.getByRole("group", { name: "사진 선택" }).getByRole("button");
      await expect(thumbnails).toHaveCount(5);
      await expect(gallery.locator('img[src$="servicegroup_06.png"]')).toHaveCount(0);
      const thumbnailGroup = gallery.getByRole("group", { name: "사진 선택" });
      assert.equal(await thumbnailGroup.evaluate((element) => element.scrollWidth <= element.clientWidth), true);
      const thumbnailPositions = await thumbnails.evaluateAll((buttons) => buttons.map((button) => button.getBoundingClientRect().y));
      assert.ok(thumbnailPositions.every((y) => Math.abs(y - thumbnailPositions[0]) < 1));
      for (let index = 0; index < 5; index += 1) {
        const thumbnail = thumbnails.nth(index);
        const source = await thumbnail.locator("img").getAttribute("src");
        await thumbnail.click();
        await expect(preview).toHaveAttribute("src", source);
        await expect.poll(() => preview.evaluate((image) => image.complete && image.naturalWidth > 0)).toBe(true);
        const centerDifference = await preview.evaluate((image) => {
          const box = image.getBoundingClientRect();
          const frame = image.parentElement.getBoundingClientRect();
          return Math.max(
            Math.abs(box.x + box.width / 2 - frame.x - frame.width / 2),
            Math.abs(box.y + box.height / 2 - frame.y - frame.height / 2),
          );
        });
        assert.ok(centerDifference < 1, "Every preview photo must be centered horizontally and vertically");
        await expectGalleryWidthsAligned(gallery);
      }
      await expect(preview).toHaveCSS("object-fit", "contain");
      await expect.poll(() => preview.evaluate((image) => image.complete && image.naturalWidth > 0)).toBe(true);
      await gallery.getByRole("button", { name: "2번 사진 보기", exact: true }).click();
      await expect(preview).toHaveAttribute("src", "/img/official/training/servicegroup/servicegroup_03.png");
      await gallery.getByRole("button", { name: "2번 사진 보기", exact: true }).press("Home");
      await expect(preview).toHaveAttribute("src", "/img/official/training/servicegroup/servicegroup_02.png");
      await gallery.getByRole("button", { name: "이전 사진", exact: true }).click();
      await expect(preview).toHaveAttribute("src", "/img/official/training/servicegroup/servicegroup_05.png");
      const previewBox = await preview.boundingBox();
      const thumbnailBox = await gallery.getByRole("button", { name: "1번 사진 보기", exact: true }).boundingBox();
      assert.ok(previewBox.width > thumbnailBox.width * 2.5);
      await expectCenteredBelowNavigation(page, dialog);

      const scrollArea = dialog.locator(".overflow-y-auto");
      assert.equal(await scrollArea.evaluate((element) => element.scrollHeight > element.clientHeight), true);
      await scrollArea.evaluate((element) => { element.scrollTop = element.scrollHeight; });
      await expect(dialog.getByRole("button", { name: "상세보기 닫기" })).toBeInViewport();
      await expectCenteredBelowNavigation(page, dialog);

      await page.setViewportSize({ width: width === 1280 ? 375 : 1024, height: 480 });
      await expectCenteredBelowNavigation(page, dialog);
      await expectGalleryWidthsAligned(gallery);
      await page.keyboard.press("Escape");
      await expect(dialog).toHaveCount(0);
      await openFirstGroup.click();
      await expect(dialog.getByRole("img", { name: "전도국 대표 이미지", exact: true })).toHaveAttribute("src", "/img/official/training/servicegroup/servicegroup_02.png");
      await dialog.getByRole("button", { name: "상세보기 닫기" }).click();

      await content.getByRole("button", { name: "상세보기" }).nth(1).click();
      await expect(dialog.getByRole("heading", { name: "새로운섬김국", exact: true })).toBeVisible();
      await expect(dialog.getByText("새로운섬김국 소개", { exact: true })).toHaveCount(0);
      await expect(dialog.getByText("작은 섬김이 모여 공동체의 힘이 됩니다", { exact: true })).toBeVisible();
      await expect(dialog.getByText("부서장 정보와 참여 문의는", { exact: false })).toBeVisible();
      await expect(dialog.getByText("등록된 사진이 없습니다.", { exact: true })).toBeVisible();
      await expectCenteredBelowNavigation(page, dialog);
      await dialog.getByRole("button", { name: "상세보기 닫기" }).click();
      await expect(dialog).toHaveCount(0);
    } finally {
      await context.close();
    }
  });
}
