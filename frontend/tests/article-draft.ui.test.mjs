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
    optimizeDeps: { entries: ["tests/article-draft-fixture.html"] },
  });
  await server.listen();
  baseURL = server.resolvedUrls.local[0];
  browser = await chromium.launch();
});

after(async () => {
  await browser?.close();
  await server?.close();
});

test("new article uses the same private draft for its images and save request", async () => {
  const context = await browser.newContext();
  await context.addInitScript(() => {
    Object.defineProperty(crypto, "randomUUID", { value: undefined });
  });
  const uploads = [];
  let payload;
  await context.route(/\/api\//, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    if (path === "/api/common/files/upload") {
      const body = request.postDataBuffer().toString("utf8");
      uploads.push(body.match(/name="refId"\r\n\r\n([^\r\n]+)/)?.[1]);
      return route.fulfill({ json: { success: true, data: { fileId: uploads.length }, statusCode: 200 } });
    }
    if (path === "/api/common/article" && request.method() === "POST") {
      const body = request.postDataBuffer().toString("utf8");
      const json = body.match(/Content-Type: application\/json\r\n\r\n([^\r\n]+)/);
      assert.ok(json);
      payload = JSON.parse(json[1]);
      return route.fulfill({ json: { success: true, data: { articleId: 42 }, statusCode: 200 } });
    }
    return route.fulfill({ json: { success: true, data: [], statusCode: 200 } });
  });
  try {
    const page = await context.newPage();
    await page.goto(`${baseURL}tests/article-draft-fixture.html`);
    await expect(page.locator(".tiptap")).toBeVisible();
    await page.locator("#article-title").fill("Test title");
    await page.locator("#article-author").fill("Author");
    await page.locator("#article-password").fill("1234");
    await page.locator("#article-password-confirm").fill("1234");
    const imageInput = page.locator('input[accept="image/*"]');
    await imageInput.setInputFiles({ name: "one.png", mimeType: "image/png", buffer: Buffer.from("image") });
    await expect.poll(() => uploads.length).toBe(1);
    await expect(page.locator(".tiptap img")).toHaveCount(1);
    await imageInput.setInputFiles({ name: "two.png", mimeType: "image/png", buffer: Buffer.from("image") });
    await expect.poll(() => uploads.length).toBe(2);
    await expect(page.locator(".tiptap img")).toHaveAttribute("src", "/api/common/files/2/download");
    assert.match(uploads[0], /^draft-[0-9a-f-]{36}$/);
    assert.equal(uploads[1], uploads[0]);
    await page.locator('input[type="file"][accept^=".jpg"]').last().setInputFiles({
      name: "blocked.exe", mimeType: "application/octet-stream", buffer: Buffer.from("invalid"),
    });
    await expect(page.getByText("허용되지 않은 파일 형식: blocked.exe")).toBeVisible();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => payload).toBeTruthy();
    assert.equal(payload.editorDraftRef, uploads[0]);
    assert.match(payload.cont, /\/api\/common\/files\/2\/download/);
  } finally {
    await context.close();
  }
});

test("a failed image upload does not send an empty draft reference", async () => {
  const context = await browser.newContext();
  let payload;
  await context.route(/\/api\//, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    if (path === "/api/common/files/upload") {
      return route.fulfill({ status: 400, json: { success: false, message: "Invalid image" } });
    }
    if (path === "/api/common/article" && request.method() === "POST") {
      const body = request.postDataBuffer().toString("utf8");
      const json = body.match(/Content-Type: application\/json\r\n\r\n([^\r\n]+)/);
      assert.ok(json);
      payload = JSON.parse(json[1]);
      return route.fulfill({ json: { success: true, data: { articleId: 42 }, statusCode: 200 } });
    }
    return route.fulfill({ json: { success: true, data: [], statusCode: 200 } });
  });

  try {
    const page = await context.newPage();
    await page.goto(`${baseURL}tests/article-draft-fixture.html`);
    await expect(page.locator(".tiptap")).toBeVisible();
    await page.locator("#article-title").fill("Test title");
    await page.locator("#article-author").fill("Author");
    await page.locator("#article-password").fill("1234");
    await page.locator("#article-password-confirm").fill("1234");
    const response = page.waitForResponse((response) =>
      new URL(response.url()).pathname === "/api/common/files/upload",
    );
    await page.locator('input[accept="image/*"]').setInputFiles({
      name: "invalid.png", mimeType: "image/png", buffer: Buffer.from("invalid"),
    });
    await response;
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect.poll(() => payload).toBeTruthy();
    assert.equal(payload.editorDraftRef, undefined);
  } finally {
    await context.close();
  }
});

test("save and cancel wait for image upload completion, including keyboard submission", async () => {
  const context = await browser.newContext();
  let releaseUpload;
  const uploadGate = new Promise((resolve) => { releaseUpload = resolve; });
  let payload;
  await context.route(/\/api\//, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    if (path === "/api/common/files/upload") {
      await uploadGate;
      return route.fulfill({ json: { success: true, data: { fileId: 1 }, statusCode: 200 } });
    }
    if (path === "/api/common/article" && request.method() === "POST") {
      const body = request.postDataBuffer().toString("utf8");
      payload = JSON.parse(body.match(/Content-Type: application\/json\r\n\r\n([^\r\n]+)/)[1]);
      return route.fulfill({ json: { success: true, data: { articleId: 42 }, statusCode: 200 } });
    }
    return route.fulfill({ json: { success: true, data: [], statusCode: 200 } });
  });
  try {
    const page = await context.newPage();
    await page.goto(`${baseURL}tests/article-draft-fixture.html`);
    await expect(page.locator(".tiptap")).toBeVisible();
    await page.locator("#article-title").fill("Test title");
    await page.locator("#article-author").fill("Author");
    await page.locator("#article-password").fill("1234");
    await page.locator("#article-password-confirm").fill("1234");
    await page.locator('input[accept="image/*"]').setInputFiles({
      name: "slow.png", mimeType: "image/png", buffer: Buffer.from("image"),
    });
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeDisabled();
    await expect(page.getByRole("button", { name: "취소", exact: true })).toBeDisabled();
    await page.locator("form").evaluate((form) => form.requestSubmit());
    assert.equal(payload, undefined);
    releaseUpload();
    await expect(page.locator(".tiptap img")).toHaveCount(1);
    await expect(page.getByRole("button", { name: "저장", exact: true })).toBeEnabled();
    await page.getByRole("button", { name: "저장", exact: true }).click();
    await expect(page.getByText("Done", { exact: true })).toBeVisible();
    assert.match(payload.cont, /\/api\/common\/files\/1\/download/);
    assert.match(payload.editorDraftRef, /^draft-/);
  } finally {
    releaseUpload();
    await context.close();
  }
});

test("cancel discards its own draft and stays on the form when cleanup fails", async () => {
  const context = await browser.newContext();
  let uploadedDraft;
  const discarded = [];
  await context.route(/\/api\//, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    if (!path.startsWith("/api/")) return route.continue();
    if (path === "/api/common/files/upload") {
      uploadedDraft = request.postDataBuffer().toString("utf8").match(/name="refId"\r\n\r\n([^\r\n]+)/)[1];
      return route.fulfill({ json: { success: true, data: { fileId: 1 }, statusCode: 200 } });
    }
    if (path.startsWith("/api/common/files/draft/") && request.method() === "DELETE") {
      discarded.push(path.substring(path.lastIndexOf("/") + 1));
      return discarded.length === 1
        ? route.fulfill({ status: 500, json: { success: false, message: "Cleanup failed" } })
        : route.fulfill({ json: { success: true, data: null, statusCode: 200 } });
    }
    return route.fulfill({ json: { success: true, data: [], statusCode: 200 } });
  });
  try {
    const page = await context.newPage();
    await page.goto(`${baseURL}tests/article-draft-fixture.html`);
    await expect(page.locator(".tiptap")).toBeVisible();
    await page.locator('input[accept="image/*"]').setInputFiles({
      name: "draft.png", mimeType: "image/png", buffer: Buffer.from("image"),
    });
    await expect(page.locator(".tiptap img")).toHaveCount(1);
    await page.getByRole("button", { name: "취소", exact: true }).click();
    await expect.poll(() => discarded.length).toBe(1);
    await expect(page.getByRole("button", { name: "취소", exact: true })).toBeEnabled();
    await expect(page.locator("#article-title")).toBeVisible();
    await page.getByRole("button", { name: "취소", exact: true }).click();
    await expect(page.getByText("Done", { exact: true })).toBeVisible();
    assert.deepEqual(discarded, [uploadedDraft, uploadedDraft]);
  } finally {
    await context.close();
  }
});
