import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import test from "node:test";
import vm from "node:vm";
import ts from "typescript";

const require = createRequire(import.meta.url);

function storage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  };
}

function load(path, dependencies = {}, globals = {}) {
  const source = readFileSync(new URL(path, import.meta.url), "utf8")
    .replace("import.meta.env.VITE_API_BASE_URL", "undefined");
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  });
  const exports = {};
  vm.runInNewContext(outputText, {
    exports, Error, ...globals,
    require: (name) => {
      if (name in dependencies) return dependencies[name];
      if (name === "axios" || name === "zustand") return require(name);
      throw new Error(`Unexpected dependency: ${name}`);
    },
  });
  return exports;
}

function setup() {
  const diagnostics = [];
  const diagnosticModule = load("../src/common/auth/authDiagnostics.ts", {}, {
    console: { info: (prefix, details) => diagnostics.push({ prefix, ...details }) },
  });
  const globals = {
    document: { cookie: "XSRF-TOKEN=test-csrf-token" },
    sessionStorage: storage(), localStorage: storage(),
  };
  const store = load("../src/common/auth/authStore.ts", { "./authDiagnostics": diagnosticModule }, globals);
  const client = load("../src/common/api/api.client.ts", {
    "../auth/authStore": store, "../auth/authDiagnostics": diagnosticModule,
  }, globals).default;
  return { ...globals, store: store.useAuthStore, client, diagnostics };
}

const user = { userId: "test-user" };
const apiError = load("../src/common/api/apiError.ts");

test("expiry notice is limited to invalidated auth and resets on login or explicit logout", () => {
  for (const reason of ["http-401", "response-401", "session-check"]) {
    const { store } = setup();
    assert.equal(store.getState().authInvalidated, false);
    store.getState().clearAuth(undefined, reason);
    assert.equal(store.getState().authInvalidated, false);
    store.getState().setAuth(user);
    const revision = store.getState().authRevision;
    store.getState().clearAuth(revision - 1, reason);
    assert.equal(store.getState().authInvalidated, false);
    store.getState().clearAuth(revision, reason);
    assert.equal(store.getState().authInvalidated, true);
    store.getState().setAuth(user);
    assert.equal(store.getState().authInvalidated, false);
    store.getState().clearAuth(undefined, reason);
    store.getState().clearAuth();
    assert.equal(store.getState().authInvalidated, false);
  }
});

test("late HTTP and envelope 401 cannot erase a newer login", async () => {
  for (const httpError of [true, false]) {
    const { store, client, diagnostics } = setup();
    store.getState().setAuth(user);
    let finish;
    let started;
    const ready = new Promise((resolve) => { started = resolve; });
    const pending = client.get("/probe", {
      adapter: (config) => new Promise((resolve, reject) => {
        finish = () => {
          const response = { config, status: httpError ? 401 : 200, data: { statusCode: 401 } };
          if (httpError) reject(new (require("axios").AxiosError)("Unauthorized", undefined, config, undefined, response));
          else resolve(response);
        };
        started();
      }),
    }).catch(() => null);
    await ready;
    store.getState().setAuth(user);
    const revision = store.getState().authRevision;
    finish();
    await pending;
    assert.equal(store.getState().isAuthenticated, true);
    assert.equal(store.getState().authRevision, revision);
    assert.equal(diagnostics.at(-1).event, "auth-clear-ignored");
    assert.equal(diagnostics.at(-1).requestRevision, revision - 1);
    assert.equal(diagnostics.at(-1).currentRevision, revision);
  }
});

test("current request 401 clears auth, but login credential failure does not", async () => {
  for (const url of ["/probe", "/auth/login"]) {
    const { store, client, diagnostics } = setup();
    store.getState().setAuth(user);
    await assert.rejects(client.post(url, {}, {
      adapter: async (config) => {
        throw new (require("axios").AxiosError)("Unauthorized", undefined, config, undefined, { status: 401 });
      },
    }));
    assert.equal(store.getState().isAuthenticated, url === "/auth/login");
    assert.equal(diagnostics.some((entry) => entry.event === "api-request-failed"
      && entry.path === url && entry.httpStatus === 401), true);
    assert.equal(diagnostics.some((entry) => entry.event === "auth-cleared"), url !== "/auth/login");
  }
});

test("session-only login removes a legacy bearer token and guards stale session checks", () => {
  const { store, localStorage, sessionStorage } = setup();
  store.getState().setAuth(user, "legacy-token");
  const oldRevision = store.getState().authRevision;
  store.getState().setAuth(user);
  store.getState().clearAuth(oldRevision);
  assert.equal(store.getState().isAuthenticated, true);
  assert.equal(localStorage.getItem("authToken"), null);
  assert.equal(JSON.parse(sessionStorage.getItem("authStore")).isAuthenticated, true);
  store.getState().clearAuth(store.getState().authRevision);
  assert.equal(store.getState().isAuthenticated, false);
});

function authApi(get) {
  return load("../src/common/auth/authApi.ts", {
    "../../common/api/api.client": { default: { get } },
    "../api/apiError": apiError,
  }).authApi;
}

test("program permissions require matching identifiers and an explicit well-formed action list", async () => {
  const entry = { programId: "PROGRAM_PASTOR", actions: ["READ", "EXPORT_PDF"] };
  let requested;
  const api = authApi(async (path) => {
    requested = path;
    return { data: { success: true, data: entry } };
  });
  assert.equal(await api.getProgramPermission("PROGRAM_PASTOR"), entry);
  assert.equal(requested, "/auth/permissions/programs/PROGRAM_PASTOR");
  for (const invalid of [
    { programId: "OTHER", actions: ["READ"] },
    { programId: "PROGRAM_PASTOR", canUpdate: true },
    { programId: "PROGRAM_PASTOR", actions: ["read"] },
    { programId: "PROGRAM_PASTOR", actions: [true] },
    null,
  ]) {
    await assert.rejects(authApi(async () => ({ data: { success: true, data: invalid } }))
      .getProgramPermission("PROGRAM_PASTOR"), /권한 응답/);
  }
});

test("session check distinguishes authenticated, expired, and failed checks", async () => {
  for (const authenticated of [true, false]) {
    assert.equal((await authApi(async () => ({
      data: { success: true, statusCode: 200, data: { authenticated } },
    })).checkSession()).authenticated, authenticated);
  }
  assert.equal((await authApi(async () => { throw { response: { status: 401 } }; }).checkSession()).authenticated, false);
  assert.equal((await authApi(async () => ({ data: { statusCode: 401 } })).checkSession()).authenticated, false);
  for (const data of [
    { success: true, data: {} },
    { success: true, data: { authenticated: "false" } },
    { success: false, data: { authenticated: false } },
  ]) {
    await assert.rejects(authApi(async () => ({ data })).checkSession(), /응답/);
  }
  await assert.rejects(authApi(async () => { throw new Error("Network failed"); }).checkSession(), /Network failed/);
  await assert.rejects(authApi(async () => {
    throw { response: { status: 503, data: { message: "Service unavailable" } } };
  }).checkSession(), /Service unavailable/);
});

test("service permission refresh does not overwrite a newer login", () => {
  const { store } = setup();
  store.getState().setAuth(user);
  const revision = store.getState().authRevision;
  store.getState().setAuth({ userId: "new-user" });
  store.getState().setServiceAccess({ erp: true, community: false, mypage: false, system: false }, revision);
  assert.equal(store.getState().user.userId, "new-user");
  assert.equal(store.getState().user.serviceAccess, undefined);
});

test("login API rejects a failure envelope even when it contains user data", async () => {
  const api = load("../src/common/auth/login/loginApi.ts", {
    "../../api/api.client": { default: { post: async () => ({ data: { success: false, data: user } }) } },
    "../../api/apiError": apiError,
  }).loginApi;
  await assert.rejects(api.login({ username: "test-user", password: "test" }), /응답/);
});

test("401 diagnostics identify the endpoint without request secrets or query parameters", async () => {
  const { store, client, diagnostics } = setup();
  store.getState().setAuth({ userId: "private-user", userName: "private-name" }, "private-bearer");
  await client.get("https://private-host/api/probe;jsessionid=private-session?token=private-query#private-hash", {
    headers: { "X-Private": "private-header" },
    adapter: async (config) => ({
      config, status: 200, data: { statusCode: 401, message: "private-message", data: { password: "private-password" } },
    }),
  });
  const failure = diagnostics.find((entry) => entry.event === "api-unauthorized");
  assert.equal(failure.path, "/api/probe");
  assert.equal(failure.requestRevision, 1);
  assert.equal(diagnostics.at(-1).reason, "response-401");
  assert.equal(store.getState().isAuthenticated, false);
  assert.doesNotMatch(JSON.stringify(diagnostics), /private-/);
});

test("login and session diagnostics record only response outcomes", async () => {
  const { client, diagnostics } = setup();
  for (const url of ["/auth/login", "/auth/check"]) {
    await client.get(url, {
      adapter: async (config) => ({
        config, status: 200, data: {
          success: true, statusCode: 200, data: { authenticated: true, userId: "private-user" },
        },
      }),
    });
  }
  const responses = diagnostics.filter((entry) => entry.event === "auth-response");
  assert.equal(responses.length, 2);
  assert.equal(responses[1].authenticated, true);
  assert.equal(responses[1].success, true);
  assert.doesNotMatch(JSON.stringify(diagnostics), /private-user/);
});

test("CSRF fetch failure is diagnosed without hiding the original request result", async () => {
  const { document, client, diagnostics } = setup();
  document.cookie = "";
  let reachedAdapter = false;
  await client.post("/auth/login", {}, {
    adapter: async (config) => {
      reachedAdapter = true;
      return { config, status: 200, data: { success: true } };
    },
  });
  assert.equal(reachedAdapter, true);
  assert.equal(diagnostics.some((entry) => entry.event === "csrf-fetch-failed"), true);
});
