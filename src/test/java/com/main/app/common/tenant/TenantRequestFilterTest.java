package com.main.app.common.tenant;

import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantRequestFilterTest {
    private final TenantDomainMapper mapper = mock(TenantDomainMapper.class);
    private final TenantRequestFilter filter = new TenantRequestFilter(new TenantDomainService(mapper), new ObjectMapper());
    private final TenantScope scope = new TenantScope(1, 2);

    @Test
    void anonymousRequestGetsResolvedScopeWithoutCreatingSession() throws Exception {
        when(mapper.selectActiveScopeByDomain("branch.example.test")).thenReturn(scope);
        var request = request("BRANCH.EXAMPLE.TEST.");
        var response = new MockHttpServletResponse();
        var called = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> {
            assertThat(req.getAttribute(TenantRequestFilter.REQUEST_SCOPE)).isEqualTo(scope);
            called.set(true);
        });

        assertThat(called).isTrue();
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void unknownAndMalformedDomainsAreRejected() throws Exception {
        var unknown = new MockHttpServletResponse();
        filter.doFilter(request("unknown.example.test"), unknown, failIfCalled());
        assertThat(unknown.getStatus()).isEqualTo(404);
        assertThat(unknown.getContentAsString()).contains("\"success\":false", "\"statusCode\":404");

        var malformed = new MockHttpServletResponse();
        filter.doFilter(request("bad:443"), malformed, failIfCalled());
        assertThat(malformed.getStatus()).isEqualTo(400);
        assertThat(malformed.getContentAsString()).contains("\"success\":false", "\"statusCode\":400");
    }

    @Test
    void authenticatedSessionCannotCrossBranch() throws Exception {
        when(mapper.selectActiveScopeByDomain("branch.example.test")).thenReturn(scope);
        var request = request("branch.example.test");
        var session = request.getSession();
        session.setAttribute("userId", "user");
        session.setAttribute(TenantRequestFilter.SESSION_SCOPE, new TenantScope(1, 1));
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, failIfCalled());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(request.getSession(false)).isSameAs(session);
    }

    @Test
    void authenticatedSessionCanContinueInItsOwnBranch() throws Exception {
        when(mapper.selectActiveScopeByDomain("branch.example.test")).thenReturn(scope);
        var request = request("branch.example.test");
        var session = request.getSession();
        session.setAttribute("userId", "user");
        session.setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);
        var called = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            assertThat(req.getAttribute(TenantRequestFilter.REQUEST_SCOPE)).isEqualTo(scope);
            called.set(true);
        });

        assertThat(called).isTrue();
        assertThat(request.getSession(false)).isSameAs(session);
    }

    @Test
    void legacyAuthenticatedSessionIsInvalidatedAndRequestIsRejected() throws Exception {
        when(mapper.selectActiveScopeByDomain("branch.example.test")).thenReturn(scope);
        var request = request("branch.example.test");
        var session = request.getSession();
        session.setAttribute("userId", "user");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, failIfCalled());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void mapperFailuresAreNotReportedAsInvalidDomains() {
        when(mapper.selectActiveScopeByDomain("branch.example.test"))
                .thenThrow(new IllegalArgumentException("database failure"));

        assertThatThrownBy(() -> filter.doFilter(request("branch.example.test"),
                new MockHttpServletResponse(), failIfCalled()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("database failure");
    }

    private static MockHttpServletRequest request(String hostname) {
        var request = new MockHttpServletRequest("GET", "/api/test");
        request.setServerName(hostname);
        return request;
    }

    private static FilterChain failIfCalled() {
        return (request, response) -> {
            throw new AssertionError("Rejected request reached the filter chain");
        };
    }
}
