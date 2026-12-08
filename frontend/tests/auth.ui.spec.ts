import { expect, test, type Page } from "@playwright/test";

async function login(page: Page) {
  await page.getByLabel("Username").fill("test-user");
  await page.getByLabel("Password").fill("test-password");
  await page.getByRole("button", { name: "Login", exact: true }).click();
}

test.beforeEach(async ({ page }) => {
  await page.route("**/api/auth/csrf", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { token: "test-csrf-token" } },
  }));
  await page.route("**/api/auth/login", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { userId: "test-user", username: "Test" } },
  }));
  await page.route("**/api/auth/terms/status", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { policies: {}, requiresReconsent: false } },
  }));
  await page.route("**/api/auth/check", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { authenticated: true, erpAllowed: true,
      communityAllowed: true, mypageAllowed: true, systemAllowed: true } },
  }));
});

test("local test login selects a branch and can enter as a user", async ({ page }) => {
  await page.route((url) => url.pathname.startsWith("/api/"), (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: null },
  }));
  await page.route("**/api/auth/csrf", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { token: "test-token" } },
  }));
  await page.route("**/api/auth/test-login/corps**", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { items: [
      { tenantId: "101", branchId: "2", corpName: "Test corp", domainName: "example.test" },
    ], hasMore: false, totalCount: 1, page: 0, pageSize: 30 } },
  }));
  let selectedScope: unknown;
  await page.route("**/api/auth/test-login/scope", (route) => {
    selectedScope = route.request().postDataJSON();
    return route.fulfill({ json: { success: true, statusCode: 200, data: null } });
  });
  await page.route("**/api/auth/test-login/users**", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { items: [
      { userId: "tester", userName: "Test user", department: "Test department", accountState: "active", selectable: true },
      { userId: "inactive", userName: "Inactive user", department: null, accountState: "inactive", selectable: false },
    ], hasMore: false, totalCount: 2, page: 0, pageSize: 30 } },
  }));
  await page.route("**/api/auth/test-login/login", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {
      userId: "tester", username: "Test user", roles: ["USER"], permissions: {},
    } },
  }));
  await page.goto("/testLogin.do");
  await page.getByRole("button", { name: /Test corp/ }).click();
  await expect.poll(() => selectedScope).toEqual({ tenantId: "101", branchId: "2" });
  await expect(page.getByRole("row", { name: /Inactive user/ }).getByText("비활성")).toBeVisible();
  await expect(page.getByRole("button", { name: /Inactive user/ })).toBeDisabled();
  await page.getByRole("button", { name: /Test user/ }).click();
  await expect(page).toHaveURL("/");
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).user.userId)).toBe("tester");
});

test("local test login can skip user selection after choosing a branch", async ({ page }) => {
  await page.route((url) => url.pathname.startsWith("/api/"), (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: null },
  }));
  await page.route("**/api/auth/csrf", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { token: "test-token" } },
  }));
  await page.route("**/api/auth/test-login/corps**", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { items: [
      { tenantId: "101", branchId: "2", corpName: "Test corp", domainName: null },
    ], hasMore: false, totalCount: 1, page: 0, pageSize: 30 } },
  }));
  await page.route("**/api/auth/test-login/users**", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { items: [], hasMore: false, totalCount: 0, page: 0, pageSize: 30 } },
  }));
  await page.goto("/testLogin.do");
  await page.getByRole("button", { name: /Test corp/ }).click();
  await page.getByRole("button", { name: "로그인 건너뛰기" }).click();
  await expect(page).toHaveURL("/");
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(false);
});

test("local test login searches and pages the branch grid on mobile", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.route("**/api/auth/test-login/corps**", (route) => {
    const url = new URL(route.request().url());
    const pageNumber = Number(url.searchParams.get("page"));
    const name = url.searchParams.get("name");
    const totalCount = name === "missing" ? 0 : 61;
    return route.fulfill({ json: { success: true, statusCode: 200, data: {
      items: totalCount ? [{ tenantId: String(pageNumber + 1), branchId: "1", corpName: `Branch ${pageNumber + 1}`, domainName: "example.test" }] : [],
      totalCount, page: pageNumber, pageSize: 30, hasMore: pageNumber < 2,
    } } });
  });
  await page.goto("/testLogin.do");
  await expect(page.getByRole("table").getByText("Branch 1")).toBeVisible();
  await page.getByLabel("기관명").fill("Branch");
  await page.getByRole("button", { name: "검색" }).click();
  await expect(page.getByText("총 61건")).toBeVisible();
  await page.getByLabel("기관명").fill("missing");
  await page.getByRole("button", { name: "3페이지" }).click();
  await expect(page.getByRole("table").getByText("Branch 3")).toBeVisible();
  await expect(page.getByRole("button", { name: "이전" })).toBeEnabled();
  await expect(page.getByRole("button", { name: "다음" })).toBeDisabled();
  await page.getByRole("button", { name: "검색" }).click();
  await expect(page.getByText("총 0건")).toBeVisible();
  await expect(page.getByText("검색 결과가 없습니다.")).toBeVisible();
  await expect(page.getByRole("button", { name: "1페이지" })).toHaveCount(0);
});

test("local test login pages users using the last submitted filters", async ({ page }) => {
  await page.route("**/api/auth/test-login/corps**", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { items: [
      { tenantId: "101", branchId: "2", corpName: "Test corp", domainName: null },
    ], totalCount: 1, page: 0, pageSize: 30, hasMore: false } },
  }));
  await page.route("**/api/auth/test-login/scope", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: null },
  }));
  await page.route("**/api/auth/test-login/users**", (route) => {
    const url = new URL(route.request().url());
    const pageNumber = Number(url.searchParams.get("page"));
    const name = url.searchParams.get("name");
    const department = url.searchParams.get("department");
    return route.fulfill({ json: { success: true, statusCode: 200, data: {
      items: [{ userId: `user${pageNumber}`, userName: `${name || "All"} ${pageNumber + 1}`,
        department: department || null, accountState: "active", selectable: true }],
      totalCount: 31, page: pageNumber, pageSize: 30, hasMore: pageNumber === 0,
    } } });
  });
  await page.goto("/testLogin.do");
  await page.getByRole("button", { name: /Test corp/ }).click();
  await page.getByLabel("이름").fill("Kim");
  await page.getByLabel("부서").fill("Choir");
  await page.getByRole("button", { name: "검색" }).click();
  await expect(page.getByText("총 31건")).toBeVisible();
  await page.getByLabel("이름").fill("unsubmitted");
  await page.getByRole("button", { name: "2페이지" }).click();
  await expect(page.getByRole("row", { name: /Kim 2/ })).toContainText("Choir");
  await expect(page.getByRole("button", { name: "다음" })).toBeDisabled();
});

test("local test login explains a missing or disabled API", async ({ page }) => {
  await page.route("**/api/auth/test-login/corps**", (route) => route.fulfill({
    status: 404,
    json: { success: false, statusCode: 404, message: "요청한 리소스를 찾을 수 없습니다." },
  }));
  await page.goto("/testLogin.do");
  await expect(page.getByRole("alert")).toContainText("APP_TEST_LOGIN_ENABLED=true");
  await expect(page.getByRole("alert")).toContainText("SERVER_ADDRESS=127.0.0.1");
});

test("local test login preserves other API errors", async ({ page }) => {
  await page.route("**/api/auth/test-login/corps**", (route) => route.fulfill({
    status: 503,
    json: { success: false, statusCode: 503, message: "조회 서비스가 일시 중단되었습니다." },
  }));
  await page.goto("/testLogin.do");
  await expect(page.getByRole("alert")).toContainText("조회 서비스가 일시 중단되었습니다.");
});

test("login enters ERP and preserves query and hash", async ({ page }) => {
  await page.goto("/tests/auth-fixture.html");
  await expect(page.getByRole("alert")).toBeEmpty();
  await login(page);
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  await expect(page.getByTestId("path")).toHaveText("/erp?menu=test#detail");
});

for (const failure of ["network", "server", "invalid"]) {
  test(`session ${failure} failure keeps auth and offers retry`, async ({ page }) => {
    await page.route("**/api/auth/check", (route) => {
      if (failure === "network") return route.abort("failed");
      return route.fulfill({
        status: failure === "server" ? 503 : 200,
        json: failure === "server"
          ? { success: false, statusCode: 503, message: "Service unavailable" }
          : { success: true, statusCode: 200, data: {} },
      });
    });
    await page.goto("/tests/auth-fixture.html");
    await login(page);
    await expect(page.getByRole("button", { name: "다시 시도" })).toBeVisible();
    await expect(page.getByTestId("path")).toHaveText("/erp?menu=test#detail");
    await expect(page.getByText("ERP content", { exact: true })).toHaveCount(0);
    expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(true);
    await page.unroute("**/api/auth/check");
    await page.route("**/api/auth/check", (route) => route.fulfill({
      json: { success: true, statusCode: 200, data: { authenticated: true, erpAllowed: true,
        communityAllowed: true, mypageAllowed: true, systemAllowed: true } },
    }));
    await page.getByRole("button", { name: "다시 시도" }).click();
    await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  });

}

for (const service of ["erp", "community", "mypage", "system"]) {
  test(`direct ${service} route rejects a disabled service`, async ({ page }) => {
    await page.route("**/api/auth/check", (route) => route.fulfill({
      json: { success: true, statusCode: 200, data: {
        authenticated: true, erpAllowed: false, communityAllowed: false,
        mypageAllowed: false, systemAllowed: false,
      } },
    }));
    await page.goto(`/tests/auth-fixture.html?path=${encodeURIComponent(`/${service}`)}`);
    await login(page);
    await expect(page.getByRole("alert")).toHaveText("이 서비스에 접근할 권한이 없습니다.");
  });
}

test("official header shows only permitted service shortcuts", async ({ page }) => {
  await page.addInitScript(() => sessionStorage.setItem("authStore", JSON.stringify({
    isAuthenticated: true, token: null, user: { userId: "test-user", userName: "Test",
      serviceAccess: { erp: true, community: false, mypage: true, system: false } },
  })));
  let allowed = true;
  let failure = false;
  await page.route(/^https?:\/\/[^/]+\/api\//, (route) => route.fulfill({
    status: failure && new URL(route.request().url()).pathname === "/api/auth/check" ? 503 : 200,
    json: { success: true, statusCode: 200, data: new URL(route.request().url()).pathname === "/api/auth/check"
      ? { authenticated: true, erpAllowed: allowed, communityAllowed: false,
        mypageAllowed: allowed, systemAllowed: false }
      : [] },
  }));
  await page.goto("/tests/auth-fixture.html?path=%2Fheader");
  const shortcuts = page.locator(".header-top-links");
  await expect(shortcuts.getByRole("link", { name: "마이페이지" })).toBeVisible();
  await expect(shortcuts.getByRole("link", { name: "ERP", exact: true })).toBeVisible();
  await expect(shortcuts.getByRole("link", { name: "커뮤니티" })).toHaveCount(0);
  await expect(shortcuts.getByRole("link", { name: "시스템관리" })).toHaveCount(0);
  allowed = false;
  await page.evaluate(() => window.dispatchEvent(new Event("focus")));
  await expect(shortcuts.getByRole("link", { name: "ERP", exact: true })).toHaveCount(0);
  await expect(shortcuts.getByRole("link", { name: "마이페이지" })).toHaveCount(0);
  failure = true;
  await page.evaluate(() => window.dispatchEvent(new Event("focus")));
  const retry = shortcuts.getByRole("button", { name: "서비스 권한 확인 실패 · 재시도" });
  await expect(retry).toBeVisible();
  failure = false;
  allowed = true;
  await retry.click();
  await expect(shortcuts.getByRole("link", { name: "ERP", exact: true })).toBeVisible();
});

test("a genuinely expired session returns to login", async ({ page }) => {
  await page.route("**/api/auth/check", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: { authenticated: false } },
  }));
  await page.goto("/tests/auth-fixture.html");
  await login(page);
  await expect(page.getByTestId("path")).toHaveText("/auth/login");
  await expect(page.getByLabel("Password")).toBeVisible();
  await expect(page.getByRole("alert")).toHaveText("로그인 상태가 만료되었거나 유효하지 않습니다. 다시 로그인해 주세요.");
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(false);
});

test("a late pre-login 401 does not log out the new session", async ({ page }) => {
  let release!: () => void;
  const held = new Promise<void>((resolve) => { release = resolve; });
  let started!: () => void;
  const ready = new Promise<void>((resolve) => { started = resolve; });
  await page.route("**/api/probe", async (route) => {
    started();
    await held;
    await route.fulfill({ status: 401, json: { success: false, statusCode: 401 } });
  });
  await page.goto("/tests/auth-fixture.html");
  await page.getByRole("button", { name: "Start request" }).click();
  await ready;
  await login(page);
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  const completed = page.waitForResponse("**/api/probe");
  release();
  await completed;
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(true);
});

test("duplicate form submissions send a single login request", async ({ page }) => {
  let count = 0;
  let release!: () => void;
  const held = new Promise<void>((resolve) => { release = resolve; });
  await page.route("**/api/auth/login", async (route) => {
    count += 1;
    await held;
    await route.fulfill({ json: { success: true, statusCode: 200, data: { userId: "test-user" } } });
  });
  await page.goto("/tests/auth-fixture.html");
  await page.getByLabel("Username").fill("test-user");
  await page.getByLabel("Password").fill("test-password");
  await page.locator("form").evaluate((form) => {
    form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
    form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
  });
  await expect.poll(() => count).toBe(1);
  release();
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  expect(count).toBe(1);
});

test("registration displays live password rules and independently toggles visibility", async ({ page }) => {
  await page.route("**/api/auth/terms/active", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {} },
  }));
  await page.goto("/tests/auth-fixture.html?path=%2Fauth%2Fregister");
  const password = page.locator("#password");
  await expect(page.getByRole("list", { name: "비밀번호 조건" })).toHaveCount(0);
  await password.fill("Ab1!");
  const rules = page.getByRole("list", { name: "비밀번호 조건" });
  await expect(rules).toContainText("미충족: 8~20자");
  await password.fill("Ab12345!");
  await expect(rules).not.toContainText("미충족:");
  await page.getByRole("button", { name: "비밀번호 표시" }).first().click();
  await expect(password).toHaveAttribute("type", "text");
  await expect(page.locator("#passwordConfirm")).toHaveAttribute("type", "password");
  await expect(page.getByText("현재 유효한 필수 약관을 불러오지 못했습니다.")).toBeVisible();
  await expect(page.getByRole("button", { name: "회원가입", exact: true })).toBeDisabled();
});

test("registration permits required consent when optional marketing is unavailable", async ({ page }) => {
  await page.route("**/api/auth/terms/active", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {
      TERMS: { termsType: "TERMS", termsVersion: "v1", title: "이용약관", content: "이용약관 본문", isRequired: true },
      PRIVACY: { termsType: "PRIVACY", termsVersion: "v1", title: "개인정보", content: "개인정보 본문", isRequired: true },
    } },
  }));
  await page.goto("/tests/auth-fixture.html?path=%2Fauth%2Fregister");
  await expect(page.locator("#agreeMarketing")).toBeDisabled();
  await expect(page.getByRole("button", { name: "회원가입", exact: true })).toBeEnabled();
  await page.locator("#agreeAll").check();
  await expect(page.locator("#agreeTerms")).toBeChecked();
  await expect(page.locator("#agreePrivacy")).toBeChecked();
  await expect(page.locator("#agreeMarketing")).not.toBeChecked();
});

test("registration ignores an ID check response for a previous input", async ({ page }) => {
  let release!: () => void;
  const held = new Promise<void>((resolve) => { release = resolve; });
  let started!: () => void;
  const ready = new Promise<void>((resolve) => { started = resolve; });
  await page.route("**/api/auth/terms/active", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {} },
  }));
  await page.route("**/api/auth/check-userid**", async (route) => {
    started();
    await held;
    await route.fulfill({ json: { success: true, statusCode: 200, data: { available: true } } });
  });
  await page.goto("/tests/auth-fixture.html?path=%2Fauth%2Fregister");
  await page.locator("#username").fill("first1");
  await page.getByRole("button", { name: "중복확인" }).first().click();
  await ready;
  await page.locator("#username").fill("second2");
  const response = page.waitForResponse("**/api/auth/check-userid**");
  release();
  await response;
  await expect(page.getByRole("button", { name: "중복확인" }).first()).toBeEnabled();
  await expect(page.getByText("사용 가능한 아이디입니다.")).toHaveCount(0);
});

test("login routes to required consent and submits the displayed versions", async ({ page }) => {
  let submitted: unknown;
  await page.route("**/api/auth/terms/status", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {
      requiresReconsent: true, agreedVersions: {}, marketingAgreed: false,
      policies: {
        TERMS: { termsType: "TERMS", termsVersion: "t2", title: "이용약관", content: "이용약관 본문" },
        PRIVACY: { termsType: "PRIVACY", termsVersion: "p2", title: "개인정보 동의", content: "개인정보 본문" },
      },
    } },
  }));
  await page.route("**/api/auth/terms/consent", (route) => {
    submitted = route.request().postDataJSON();
    return route.fulfill({ json: { success: true, statusCode: 200, data: null } });
  });
  await page.goto("/tests/auth-fixture.html?path=%2Fauth%2Flogin");
  await login(page);
  await expect(page.getByRole("heading", { name: "변경된 약관 동의" })).toBeVisible();
  await page.getByLabel("이용약관 (필수)").check();
  await page.getByLabel("개인정보 동의 (필수)").check();
  await page.getByRole("button", { name: "동의하고 계속" }).click();
  await expect.poll(() => submitted).toEqual({ items: [
    { termsType: "TERMS", termsVersion: "t2", isAgreed: true },
    { termsType: "PRIVACY", termsVersion: "p2", isAgreed: true },
  ] });
});

test("marketing preference is stored and restored after reloading", async ({ page }) => {
  let newsletter = true;
  await page.route("**/api/auth/terms/active", (route) => route.fulfill({
    json: { success: true, statusCode: 200, data: {
      MARKETING: { termsType: "MARKETING", termsVersion: "m1", title: "마케팅 동의", content: "동의 내용" },
    } },
  }));
  await page.route("**/api/mypage/user/notifications", (route) => {
    if (route.request().method() === "PUT") newsletter = route.request().postDataJSON().newsletter;
    return route.fulfill({ json: { success: true, statusCode: 200, data: { newsletter } } });
  });
  await page.goto("/tests/auth-fixture.html?path=%2Fnotifications-test");
  const toggle = page.getByRole("switch", { name: "마케팅 정보 수신 동의" });
  await expect(toggle).toHaveAttribute("aria-checked", "true");
  await toggle.click();
  await page.getByRole("button", { name: "저장" }).click();
  await expect(page.getByText("알림 설정이 저장되었습니다.")).toBeVisible();
  await page.reload();
  await expect(toggle).toHaveAttribute("aria-checked", "false");
});

test("a current ERP request 401 expires auth", async ({ page }) => {
  const diagnostics: string[] = [];
  page.on("console", async (message) => {
    if (message.text().includes("[AuthDiagnostic]")) {
      diagnostics.push(JSON.stringify(await Promise.all(message.args().map((argument) => argument.jsonValue()))));
    }
  });
  await page.route("**/api/probe", (route) => route.fulfill({
    status: 401, json: { success: false, statusCode: 401 },
  }));
  await page.goto("/tests/auth-fixture.html");
  await login(page);
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Start request" }).click();
  await expect(page.getByTestId("path")).toHaveText("/auth/login");
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(false);
  await expect(page.getByRole("alert")).toHaveText("로그인 상태가 만료되었거나 유효하지 않습니다. 다시 로그인해 주세요.");
  await expect.poll(() => diagnostics.some((message) => message.includes("api-request-failed") && message.includes("/probe"))).toBe(true);
  await expect.poll(() => diagnostics.some((message) => message.includes("auth-cleared") && message.includes("http-401"))).toBe(true);
});

test("a stale negative session check cannot undo a newer login", async ({ page }) => {
  let release!: () => void;
  const held = new Promise<void>((resolve) => { release = resolve; });
  let oldRequests = 0;
  let holdChecks = true;
  await page.route("**/api/auth/check", async (route) => {
    const old = holdChecks;
    if (old) {
      oldRequests += 1;
      await held;
    }
    await route.fulfill({ json: {
      success: true, statusCode: 200, data: { authenticated: !old, erpAllowed: true,
        communityAllowed: true, mypageAllowed: true, systemAllowed: true },
    } });
  });
  await page.goto("/tests/auth-fixture.html");
  await login(page);
  await expect.poll(() => oldRequests).toBeGreaterThan(0);
  holdChecks = false;
  await page.getByRole("button", { name: "New login" }).click();
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  const completed = page.waitForResponse("**/api/auth/check");
  release();
  await completed;
  await expect(page.getByText("ERP content", { exact: true })).toBeVisible();
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("authStore")!).isAuthenticated)).toBe(true);
});
