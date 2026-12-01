import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const SRC_BASE = new URL("../src/common/", import.meta.url);

function transpile(relativePath) {
  const source = readFileSync(new URL(relativePath, SRC_BASE), "utf8");
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  });
  return outputText;
}

function loadApi(respond) {
  const exports = {};
  const calls = [];
  const client = {};
  for (const method of ["get", "post", "put", "delete", "patch"]) {
    client[method] = (url, ...rest) => {
      calls.push({ method, url, rest });
      return respond({ method, url, rest });
    };
  }
  vm.runInNewContext(transpile("article/ArticleApi.ts"), {
    exports,
    URLSearchParams,
    require(name) {
      if (name.endsWith("api.client")) return { default: client };
      if (name.endsWith("apiError")) {
        return {
          getApiErrorMessage: (error, fallback) => (error && error.message) || fallback,
        };
      }
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return { api: exports.articleApi, calls };
}

const ok = (data, message = "성공") => ({
  data: { success: true, data, message, statusCode: 200 },
});
const fail = (message) => ({
  data: { success: false, data: null, message, statusCode: 500 },
});
const plain = (value) => JSON.parse(JSON.stringify(value));

test("게시글 목록 API는 업무 실패와 형식 오류를 오류로 전달한다", async () => {
  const page = {
    content: [{
      articleId: 1,
      title: "부활절 예배 안내",
      menuKey: "NOTICE",
      templateCode: "DEFAULT",
    }],
    totalElements: 1,
    totalPages: 1,
    number: 0,
    size: 10,
  };

  const loaded = loadApi(async () => ok(page));
  assert.deepEqual(
    plain(await loaded.api.getList({ menuKey: "NOTICE", page: 0, size: 10, keyword: "" })),
    page,
  );
  assert.equal(loaded.calls[0].method, "get");
  assert.match(loaded.calls[0].url, /^\/common\/article\?/);
  assert.match(loaded.calls[0].url, /menuKey=NOTICE/);
  assert.equal(loaded.calls[0].url.includes("keyword="), false);

  const failed = loadApi(async () => fail("조회 권한이 없습니다."));
  await assert.rejects(() => failed.api.getList({ menuKey: "NOTICE" }), /조회 권한이 없습니다\./);

  const noMessage = loadApi(async () => fail(""));
  await assert.rejects(
    () => noMessage.api.getList({ menuKey: "NOTICE" }),
    /게시글 목록 조회에 실패했습니다\./,
  );

  const nullPayload = loadApi(async () => ok(null));
  await assert.rejects(
    () => nullPayload.api.getList({ menuKey: "NOTICE" }),
    /게시글 목록 응답 형식이 올바르지 않습니다\./,
  );

  const noContent = loadApi(async () => ok({ items: [] }));
  await assert.rejects(
    () => noContent.api.getList({ menuKey: "NOTICE" }),
    /게시글 목록 응답 형식이 올바르지 않습니다\./,
  );

  const invalidPage = loadApi(async () =>
    ok({
      content: [{ articleId: 1, title: "게시글", menuKey: "NOTICE", templateCode: "DEFAULT" }],
      totalElements: "1",
      totalPages: 1,
      number: 0,
      size: 10,
    }),
  );
  await assert.rejects(
    () => invalidPage.api.getList({ menuKey: "NOTICE" }),
    /게시글 목록 응답 형식이 올바르지 않습니다\./,
  );

  const invalidRow = loadApi(async () =>
    ok({
      content: [{ title: "게시글" }],
      totalElements: 1,
      totalPages: 1,
      number: 0,
      size: 10,
    }),
  );
  await assert.rejects(
    () => invalidRow.api.getList({ menuKey: "NOTICE" }),
    /게시글 목록 응답 형식이 올바르지 않습니다\./,
  );
});

test("게시글 상세·이전다음 API는 빈 응답을 화면에 감추지 않고 오류로 알린다", async () => {
  const article = {
    articleId: 7,
    title: "부활절 안내",
    contentHtml: "<p>본문</p>",
    menuKey: "NOTICE",
    templateCode: "DEFAULT",
  };

  const loaded = loadApi(async () => ok(article));
  assert.deepEqual(plain(await loaded.api.getView(7)), article);
  assert.equal(loaded.calls[0].method, "get");
  assert.equal(loaded.calls[0].url, "/common/article/7");
  assert.equal(loaded.calls[0].rest[0].params.password, undefined);

  const secret = loadApi(async () => fail("비밀글로 설정된 게시글은 비밀번호가 필요합니다."));
  await assert.rejects(() => secret.api.getView(7), /비밀번호가 필요합니다\./);

  const missing = loadApi(async () => ok(null));
  await assert.rejects(() => missing.api.getView(7), /게시글 응답 형식이 올바르지 않습니다\./);

  const malformedArticle = loadApi(async () => ok({ title: "ID 누락" }));
  await assert.rejects(
    () => malformedArticle.api.getView(7),
    /게시글 응답 형식이 올바르지 않습니다\./,
  );

  const prevNextData = { prevId: 6, nextId: 8, prevTitle: "이전 글", nextTitle: "다음 글" };
  const prevNext = loadApi(async () => ok(prevNextData));
  assert.deepEqual(plain(await prevNext.api.getPrevNext(7, "NOTICE", "DEFAULT")), prevNextData);
  assert.match(prevNext.calls[0].url, /^\/common\/article\/7\/prev-next\?/);
  assert.match(prevNext.calls[0].url, /menuKey=NOTICE/);
  assert.match(prevNext.calls[0].url, /sortField=created_at/);

  const prevNextBroken = loadApi(async () => ok(null));
  await assert.rejects(
    () => prevNextBroken.api.getPrevNext(7, "NOTICE", "DEFAULT"),
    /이전·다음글 응답 형식이 올바르지 않습니다\./,
  );
  const malformedPrevNext = loadApi(async () =>
    ok({ prevId: "6", nextId: null, prevTitle: "이전 글", nextTitle: null }),
  );
  await assert.rejects(
    () => malformedPrevNext.api.getPrevNext(7, "NOTICE", "DEFAULT"),
    /이전·다음글 응답 형식이 올바르지 않습니다\./,
  );
});

test("게시글 저장·수정·삭제 API는 success를 확인해야 성공으로 처리한다", async () => {
  const form = { title: "새 소식" };

  const savedArticle = {
    articleId: 9,
    title: "새 소식",
    menuKey: "NOTICE",
    templateCode: "DEFAULT",
  };
  const saved = loadApi(async ({ method }) =>
    method === "delete" ? ok(null, "삭제되었습니다.") : ok(savedArticle),
  );
  assert.deepEqual(plain(await saved.api.save(form)), savedArticle);
  assert.equal(saved.calls[0].method, "post");
  assert.equal(saved.calls[0].url, "/common/article");
  assert.equal(saved.calls[0].rest[1].headers["Content-Type"], "multipart/form-data");

  assert.deepEqual(plain(await saved.api.update(9, form)), savedArticle);
  assert.equal(saved.calls[1].method, "put");
  assert.equal(saved.calls[1].url, "/common/article/9");

  assert.equal(await saved.api.delete(9), undefined);
  assert.equal(saved.calls[2].method, "delete");
  assert.equal(saved.calls[2].url, "/common/article/9");

  const failed = loadApi(async () => fail("로그인이 필요합니다."));
  await assert.rejects(() => failed.api.save(form), /로그인이 필요합니다\./);
  await assert.rejects(() => failed.api.update(9, form), /로그인이 필요합니다\./);
  await assert.rejects(() => failed.api.delete(9), /로그인이 필요합니다\./);

  const broken = loadApi(async () => ok(null));
  await assert.rejects(
    () => broken.api.save(form),
    /게시글 저장 응답 형식이 올바르지 않습니다\./,
  );
  await assert.rejects(
    () => broken.api.update(9, form),
    /게시글 수정 응답 형식이 올바르지 않습니다\./,
  );
});

test("비밀번호 확인·배너·슬라이드 순서 API는 형식을 검증하고 실패를 전달한다", async () => {
  const allowed = loadApi(async () => ok(true));
  assert.equal(await allowed.api.verifyPassword(7, "1234"), true);
  assert.equal(allowed.calls[0].method, "post");
  assert.equal(allowed.calls[0].url, "/common/article/7/verify-password");
  assert.equal(allowed.calls[0].rest[1].params.password, "1234");

  // 업무상 '불일치'는 실패 응답이 아니라 data=false로 전달된다.
  const denied = loadApi(async () => ok(false));
  assert.equal(await denied.api.verifyPassword(7, "0000"), false);

  const brokenPassword = loadApi(async () => ok("true"));
  await assert.rejects(
    () => brokenPassword.api.verifyPassword(7, "1234"),
    /비밀번호 확인 응답 형식이 올바르지 않습니다\./,
  );

  const banners = [{
    articleId: 3,
    title: "부활절 팝업",
    menuKey: "BANNER",
    templateCode: "POPUP",
  }];
  const loadedBanners = loadApi(async () => ok(banners));
  assert.deepEqual(plain(await loadedBanners.api.getBanners("POPUP", 3)), banners);
  assert.equal(loadedBanners.calls[0].method, "get");
  assert.match(loadedBanners.calls[0].url, /^\/common\/article\/banners\?/);
  assert.match(loadedBanners.calls[0].url, /templateCode=POPUP/);
  assert.match(loadedBanners.calls[0].url, /size=3/);

  // 백엔드는 목록을 배열로 반환하므로 페이지 객체 형태는 형식 오류다.
  const pageShape = loadApi(async () => ok({ content: [] }));
  await assert.rejects(
    () => pageShape.api.getBanners("SLIDE"),
    /배너 응답 형식이 올바르지 않습니다\./,
  );

  const reordered = loadApi(async () => ok(null, "슬라이드 순서가 변경되었습니다."));
  assert.equal(await reordered.api.reorderSlides([2, 1]), undefined);
  assert.equal(reordered.calls[0].method, "patch");
  assert.equal(reordered.calls[0].url, "/common/article/slides/reorder");
  assert.deepEqual(plain(reordered.calls[0].rest[0]), [2, 1]);

  const reorderFailed = loadApi(async () => fail("순서를 변경할 권한이 없습니다."));
  await assert.rejects(
    () => reorderFailed.api.reorderSlides([2, 1]),
    /순서를 변경할 권한이 없습니다\./,
  );
});
