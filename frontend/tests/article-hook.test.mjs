import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const source = readFileSync(
  new URL("../src/common/article/ArticleHook.ts", import.meta.url),
  "utf8",
);
const { outputText } = ts.transpileModule(source, {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
});

function loadHook(articleApi) {
  const exports = {};
  const states = [];
  vm.runInNewContext(outputText, {
    exports,
    require(name) {
      if (name === "react") {
        return {
          useState(initialValue) {
            const state = { value: initialValue };
            states.push(state);
            return [
              initialValue,
              (nextValue) => {
                state.value =
                  typeof nextValue === "function" ? nextValue(state.value) : nextValue;
              },
            ];
          },
          useRef(initialValue) {
            return { current: initialValue };
          },
          useCallback(callback) {
            return callback;
          },
        };
      }
      if (name === "./ArticleApi") return { articleApi };
      throw new Error("Unexpected dependency: " + name);
    },
  });
  return { hook: exports.useArticle(), states };
}

function deferred() {
  let resolve;
  const promise = new Promise((resolvePromise) => {
    resolve = resolvePromise;
  });
  return { promise, resolve };
}

test("게시글 목록은 가장 최근 요청 결과만 반영한다", async () => {
  const requests = [];
  const articleApi = {
    getList: (query) => {
      const request = deferred();
      requests.push({ query, ...request });
      return request.promise;
    },
  };
  const { hook, states } = loadHook(articleApi);

  const olderLoad = hook.loadList({ keyword: "이전 검색" });
  const newerLoad = hook.loadList({ keyword: "최신 검색" });
  const newerPage = {
    content: [{ articleId: 2, title: "최신 결과" }],
    totalElements: 1,
    totalPages: 1,
  };
  requests[1].resolve(newerPage);
  await newerLoad;
  requests[0].resolve({
    content: [{ articleId: 1, title: "이전 결과" }],
    totalElements: 1,
    totalPages: 1,
  });
  await olderLoad;

  assert.equal(states[0].value[0].title, "최신 결과");
  assert.equal(states[4].value, false);
  assert.equal(states[5].value, null);
});

test("비밀번호 확인 통신 오류는 호출부로 전달한다", async () => {
  const { hook } = loadHook({
    verifyPassword: async () => {
      throw new Error("서비스를 사용할 수 없습니다.");
    },
  });

  await assert.rejects(
    () => hook.verifyPassword(7, "1234"),
    /서비스를 사용할 수 없습니다\./,
  );
});
