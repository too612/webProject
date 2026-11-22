package com.main.app.common.auth.testlogin;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import com.main.app.common.auth.PermissionMapper;
import com.main.app.common.auth.UserMapper;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.menu.MenuService;
import com.main.app.common.tenant.TenantDomainMapper;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.HistoryService;
import com.main.app.official.about.history.dto.HistoryDto;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.test-login.enabled=true",
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:postgresql://localhost:5432/DEV",
        "spring.datasource.hikari.initialization-fail-timeout=-1",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
        "spring.jpa.hibernate.ddl-auto=none",
        "app.scheduler.enabled=false"
})
class TestLoginFlowTest {
    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;
    @MockitoBean TenantDomainMapper domains;
    @MockitoBean UserMapper users;
    @MockitoBean PermissionMapper permissions;
    @MockitoBean MenuService menus;
    @MockitoBean HistoryService history;
    @LocalServerPort int port;
    private MockMvc mvc;
    private final TenantScope scope = new TenantScope(101, 2);
    private UserDto user;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        when(domains.selectActiveScope(scope)).thenReturn(scope);
        when(menus.getHierarchicalMenus(any())).thenReturn(List.of());
        user = new UserDto();
        user.setUserId("tester");
        user.setUserName("Tester");
        user.setStatus("A");
        user.setUseYn("Y");
        user.setErpYn("Y");
        user.setCommunityYn("Y");
        user.setMypageYn("Y");
        user.setSystemYn("Y");
        when(users.selectUserByUserId(scope, "tester")).thenReturn(user);
        when(permissions.selectRoleIdsByUserId(scope, "tester")).thenReturn(List.of("USER"));
        when(permissions.selectEffectivePermissionsByUserId(scope, "tester")).thenReturn(List.of());
        when(history.getHistory(scope)).thenReturn(new HistoryDto());
    }

    @Test
    void selectedScopeSurvivesLoginAndAuthenticatesFollowingRequests() throws Exception {
        var csrf = mvc.perform(local(get("/api/auth/csrf")))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrf).isNotNull();
        var selected = mvc.perform(local(post("/api/auth/test-login/scope"))
                        .cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantId\":\"101\",\"branchId\":\"2\"}"))
                .andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) selected.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(local(get("/api/official/about/history/getInfo")).session(session))
                .andExpect(status().isOk());
        String scopeSessionId = session.getId();
        mvc.perform(local(post("/api/auth/test-login/login")).session(session)
                        .cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"userId\":\"tester\"}"))
                .andExpect(status().isOk());
        assertThat(session.getId()).isNotEqualTo(scopeSessionId);
        assertThat(session.getAttribute(TenantDomainService.LOCAL_TEST_SCOPE)).isEqualTo(scope);
        assertThat(session.getAttribute(TenantRequestFilter.SESSION_SCOPE)).isEqualTo(scope);
        String loginSessionId = session.getId();
        mvc.perform(local(get("/api/auth/check")).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.authenticated").value(true))
                .andExpect(jsonPath("$.data.erpAllowed").value(true));
        assertThat(session.getId()).isEqualTo(loginSessionId);
        mvc.perform(local(get("/api/auth/me")).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value("tester"));
        mvc.perform(local(get("/api/official/about/history/getInfo")).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void serviceFlagsAreEnforcedAndRevocationAppliesToTheNextRequest() throws Exception {
        var session = new MockHttpSession();
        session.setAttribute(TenantDomainService.LOCAL_TEST_SCOPE, scope);
        session.setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);
        session.setAttribute("userId", "tester");
        for (String service : List.of("erp", "community", "mypage", "system")) {
            mvc.perform(local(get("/api/" + service + "/missing-endpoint")).session(session))
                    .andExpect(status().isNotFound());
        }
        user.setErpYn("N");
        mvc.perform(local(get("/api/erp/missing-endpoint")).session(session)).andExpect(status().isForbidden());
        mvc.perform(local(get("/api/system/missing-endpoint")).session(session)).andExpect(status().isNotFound());
        user.setCommunityYn("N");
        user.setMypageYn("N");
        user.setSystemYn("N");
        for (String service : List.of("erp", "community", "mypage", "system")) {
            mvc.perform(local(get("/api/" + service + "/missing-endpoint")).session(session))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(local(get("/api/common/popup/employee/getInfo")).session(session))
                .andExpect(status().isForbidden());
        mvc.perform(local(get("/api/auth/check")).session(session))
                .andExpect(jsonPath("$.data.erpAllowed").value(false));
        mvc.perform(local(get("/api/official/about/history/getInfo")).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void simultaneousRequestsKeepTheSessionEstablishedByTestLogin() throws Exception {
        var cookies = new CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL);
        var client = HttpClient.newBuilder().cookieHandler(cookies).build();
        String base = "http://localhost:" + port;
        var csrfResponse = client.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResponse.statusCode()).isEqualTo(200);
        String csrf = cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                .findFirst().orElseThrow().getValue();
        for (var entry : List.of(
                new String[] {"/scope", "{\"tenantId\":\"101\",\"branchId\":\"2\"}"},
                new String[] {"/login", "{\"userId\":\"tester\"}"})) {
            var request = HttpRequest.newBuilder(URI.create(base + "/api/auth/test-login" + entry[0]))
                    .header("Content-Type", "application/json").header("X-XSRF-TOKEN", csrf)
                    .POST(HttpRequest.BodyPublishers.ofString(entry[1])).build();
            assertThat(client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
        }
        String loginSessionId = cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("JSESSIONID"))
                .findFirst().orElseThrow().getValue();
        var check = HttpRequest.newBuilder(URI.create(base + "/api/auth/check")).GET().build();
        var requests = IntStream.range(0, 8)
                .mapToObj(index -> client.sendAsync(check, HttpResponse.BodyHandlers.ofString())).toList();
        CompletableFuture.allOf(requests.toArray(CompletableFuture[]::new)).join();
        for (var future : requests) {
            var response = future.join();
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains("\"authenticated\":true", "\"erpAllowed\":true");
            assertThat(response.headers().allValues("Set-Cookie"))
                    .noneMatch(cookie -> cookie.startsWith("JSESSIONID="));
        }
        assertThat(cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("JSESSIONID"))
                .findFirst().orElseThrow().getValue()).isEqualTo(loginSessionId);
    }

    private MockHttpServletRequestBuilder local(MockHttpServletRequestBuilder builder) {
        return builder.with(request -> {
            request.setServerName("localhost");
            request.setRemoteAddr("127.0.0.1");
            request.setLocalAddr("127.0.0.1");
            return request;
        });
    }
}
