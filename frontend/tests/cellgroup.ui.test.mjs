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
    return Math.abs(box.y + box.height / 2 - (page.viewportSize().height + header.y + header.height) / 2);
  }).toBeLessThan(2);
  const box = await dialog.boundingBox();
  const header = await page.locator("header.header").boundingBox();
  const viewport = page.viewportSize();
  assert.ok(box.y >= header.y + header.height + 11);
  assert.ok(box.y + box.height <= viewport.height - 11);
  assert.ok(box.x >= 11 && box.x + box.width <= viewport.width - 11);
  assert.ok(Math.abs(box.x + box.width / 2 - viewport.width / 2) < 2);
  assert.equal(await dialog.getByRole("button", { name: "상세보기 닫기" }).evaluate((button) => {
    const rect = button.getBoundingClientRect();
    return button.contains(document.elementFromPoint(rect.x + rect.width / 2, rect.y + rect.height / 2));
  }), true);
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
  test(`셀가족공동체는 조회 정보와 메뉴 헤더를 보존하고 상세를 안전하게 표시한다 (${width}px)`, async () => {
    const context = await browser.newContext({ viewport: { width, height: 900 } });
    try {
      await context.addInitScript(() => {
        sessionStorage.setItem("authStore", JSON.stringify({
          isAuthenticated: true, user: { name: "Test", permissions: {} }, token: null,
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
              menuId: "M_MAIN_03_01", parentId: "M_MAIN_03", level: 2, orderNo: 1,
              menuName: "메뉴의 셀가족 제목", menuSummary: "메뉴의 셀가족 설명",
              path: "/training/cellgroup",
            }],
          }];
        } else if (path === "/api/official/training/cellgroup") {
          data = {
            headline: "API의 별도 제목", summary: "API의 별도 소개",
            categories: [
              { code: "DB-MEN", name: "남성공동체" },
              { code: "DB-WOMEN", name: "여성공동체" },
              { code: "DB-YOUTH", name: "청년공동체" },
            ],
            groups: [
              {
                deptCode: "D000009", subtitle: "다른 식별자", title: "남A1셀",
                categoryCode: "DB-MEN", categoryName: "남성공동체",
                description: "DB에서 등록한 남A1셀 소개", meetingInfo: "담당자가 등록한 모임 안내",
                pastorName: "담당 목회자 이름", elderName: null,
                imageUrl: "/img/official/training/cellgroup/cellgroup_m01.png",
                imageUrls: [
                  "/img/official/training/cellgroup/cellgroup_m01.png",
                  "/img/official/training/cellgroup/cellgroup_m02.png",
                  "/img/official/training/cellgroup/cellgroup_m02.png",
                  "/img/official/training/cellgroup/cellgroup_m03.png",
                  "/img/official/training/cellgroup/cellgroup_m04.png",
                  "/img/official/training/cellgroup/cellgroup_w01.png",
                  "/img/official/training/cellgroup/cellgroup_w02.png",
                ],
                members: [
                  { name: "실제 셀리더 이름", role: "셀리더" },
                  ...Array.from({ length: 20 }, (_, index) => ({ name: `구성원 ${index + 1}`, role: "셀원" })),
                ],
              },
              { title: "코드없는셀", categoryCode: "DB-MEN", categoryName: "남성공동체", description: "첫 번째 코드 없는 셀 소개", members: [] },
              { title: "코드없는셀", categoryCode: "DB-MEN", categoryName: "남성공동체", description: "두 번째 코드 없는 셀 소개", members: [] },
              { deptCode: "NEW-WOMEN-CELL", title: "여A1", categoryCode: "DB-WOMEN", categoryName: "여성공동체", description: "조회된 여성 셀 소개", members: [] },
              ...(width === 1280 ? [{
                deptCode: "NEW-YOUTH-CELL", title: "청A1", categoryCode: "DB-YOUTH", categoryName: "청년공동체",
                description: "조회된 청년 셀 소개", members: [],
              }] : []),
            ],
          };
        }
        return route.fulfill({ json: { success: true, data, statusCode: 200 } });
      });
      const page = await context.newPage();
      await page.goto(`${baseURL}training/cellgroup`);
      const content = page.locator(".content-area");
      await expect(content.getByRole("heading", { name: "메뉴의 셀가족 제목", exact: true })).toBeVisible();
      await expect(content.getByText("메뉴의 셀가족 설명", { exact: true })).toHaveCount(1);
      await expect(content.getByText("API의 별도 제목", { exact: true })).toHaveCount(0);
      await expect(content.getByText("API의 별도 소개", { exact: true })).toHaveCount(0);
      await expect(content.getByRole("heading", { name: "남A1셀", exact: true })).toBeVisible();
      await expect(content.getByRole("heading", { name: "남A1셀셀", exact: true })).toHaveCount(0);
      await expect(content.getByText("DB에서 등록한 남A1셀 소개", { exact: true })).toBeVisible();
      await expect(content.getByText("일과 육아로 바쁜 아빠들의 금요일 밤", { exact: true })).toHaveCount(0);
      const cardImage = content.locator("article").first().getByRole("img");
      await expect(cardImage).toHaveCSS("object-fit", "cover");
      const cardImageBox = await cardImage.boundingBox();
      assert.ok(Math.abs(cardImageBox.width / cardImageBox.height - 16 / 9) < 0.02);

      const filters = content.getByRole("group", { name: "공동체 분류" });
      await expect(filters.getByRole("button")).toHaveCount(4);
      assert.equal(await filters.evaluate((element) => element.scrollWidth <= element.clientWidth), true);
      const filterBoxes = await filters.getByRole("button").evaluateAll((buttons) =>
        buttons.map((button) => ({ x: button.getBoundingClientRect().x, y: button.getBoundingClientRect().y })),
      );
      assert.equal(filterBoxes[0].y === filterBoxes[3].y, width === 1280);
      const menFilter = filters.getByRole("button", { name: "남성공동체 3개 셀", exact: true });
      await menFilter.click();
      await expect(content.locator("article")).toHaveCount(3);
      await expect(menFilter).toHaveAttribute("aria-pressed", "true");
      await content.getByRole("button", { name: "모임 둘러보기" }).first().click();
      const dialog = page.getByRole("dialog");
      await expect(dialog.getByRole("heading", { name: "남A1셀", exact: true })).toBeVisible();
      await expect(dialog.getByText("DB에서 등록한 남A1셀 소개", { exact: true })).toBeVisible();
      await expect(dialog.getByText("실제 셀리더 이름", { exact: false })).toHaveCount(2);
      await expect(dialog.getByText("담당 목회자 이름", { exact: true })).toBeVisible();
      await expect(dialog.getByText("담당자가 등록한 모임 안내", { exact: true })).toBeVisible();
      await expect(dialog.getByText("매주 금요일 저녁 7시 30분", { exact: true })).toHaveCount(0);
      await expect(dialog.getByText("본관 2층 남A1셀실", { exact: true })).toHaveCount(0);
      await expect(dialog.getByText("안녕하세요,", { exact: false })).toHaveCount(0);
      await expect(dialog.getByRole("heading", { name: "현장 스냅" })).toHaveCount(0);
      await expect(dialog.getByRole("button", { name: /청강·구경 신청/ })).toHaveCount(0);
      const gallery = dialog.getByRole("region", { name: "남A1셀 사진 갤러리", exact: true });
      const preview = gallery.getByRole("img", { name: "남A1셀 대표 이미지", exact: true });
      const thumbnails = gallery.getByRole("group", { name: "사진 선택" }).getByRole("button");
      await expect(thumbnails).toHaveCount(5);
      await expect(gallery.locator('img[src$="cellgroup_w02.png"]')).toHaveCount(0);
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
      await expect(preview).toHaveAttribute("src", "/img/official/training/cellgroup/cellgroup_m02.png");
      await expect(gallery.getByRole("button", { name: "2번 사진 보기", exact: true })).toHaveAttribute("aria-pressed", "true");
      await gallery.getByRole("button", { name: "2번 사진 보기", exact: true }).press("ArrowLeft");
      await expect(preview).toHaveAttribute("src", "/img/official/training/cellgroup/cellgroup_m01.png");
      await gallery.getByRole("button", { name: "다음 사진", exact: true }).click();
      await expect(preview).toHaveAttribute("src", "/img/official/training/cellgroup/cellgroup_m02.png");
      const previewBox = await preview.boundingBox();
      const thumbnailBox = await gallery.getByRole("button", { name: "1번 사진 보기", exact: true }).boundingBox();
      assert.ok(previewBox.width > thumbnailBox.width * 2.5);
      await expectCenteredBelowNavigation(page, dialog);
      const scrollArea = dialog.locator(".overflow-y-auto");
      assert.equal(await scrollArea.evaluate((element) => element.scrollHeight > element.clientHeight), true);
      await scrollArea.evaluate((element) => { element.scrollTop = element.scrollHeight; });
      await expect(dialog.getByRole("button", { name: "상세보기 닫기" })).toBeInViewport();
      await page.setViewportSize({ width: width === 1280 ? 375 : 1024, height: 480 });
      await expectCenteredBelowNavigation(page, dialog);
      await expectGalleryWidthsAligned(gallery);
      await page.keyboard.press("Escape");
      await expect(dialog).toHaveCount(0);

      await filters.getByRole("button", { name: "여성공동체 1개 셀", exact: true }).click();
      await expect(content.locator("article")).toHaveCount(1);
      await content.getByRole("button", { name: "모임 둘러보기" }).click();
      await expect(dialog.getByRole("heading", { name: "여A1셀", exact: true })).toBeVisible();
      await expect(dialog.getByText("조회된 여성 셀 소개", { exact: true })).toBeVisible();
      await expect(dialog.getByRole("group", { name: "사진 선택" }).getByRole("button")).toHaveCount(1);
      await expect(dialog.getByRole("button", { name: "다음 사진", exact: true })).toHaveCount(0);
      await dialog.getByRole("button", { name: "상세보기 닫기" }).click();

      const youthFilter = filters.getByRole("button", { name: `청년공동체 ${width === 1280 ? 1 : 0}개 셀`, exact: true });
      await youthFilter.focus();
      await page.keyboard.press("Enter");
      await expect(youthFilter).toHaveAttribute("aria-pressed", "true");
      await expect(content.locator("article")).toHaveCount(width === 1280 ? 1 : 0);
      if (width === 1280) {
        await expect(content.getByRole("heading", { name: "청A1셀", exact: true })).toBeVisible();
      } else {
        await expect(content.getByText("조건에 맞는 셀을 찾지 못했습니다.", { exact: true })).toBeVisible();
      }

      await filters.getByRole("button", { name: `전체 ${width === 1280 ? 5 : 4}개 셀`, exact: true }).click();
      await content.getByRole("button", { name: "모임 둘러보기" }).nth(2).click();
      await expect(dialog.getByRole("heading", { name: "코드없는셀", exact: true })).toBeVisible();
      await expect(dialog.getByText("두 번째 코드 없는 셀 소개", { exact: true })).toBeVisible();
      await expect(dialog.getByText("첫 번째 코드 없는 셀 소개", { exact: true })).toHaveCount(0);
      await expect(dialog.getByText("등록된 셀리더 정보가 없습니다.", { exact: true })).toBeVisible();
      await expect(dialog.getByText("등록된 구성원 정보가 없습니다.", { exact: true })).toBeVisible();
      await expect(dialog.locator("img")).toHaveCount(0);
      await expect(dialog.getByText("등록된 사진이 없습니다.", { exact: true })).toBeVisible();
      await expectCenteredBelowNavigation(page, dialog);
      await dialog.getByRole("button", { name: "상세보기 닫기" }).click();
      await expect(dialog).toHaveCount(0);
    } finally {
      await context.close();
    }
  });
}
