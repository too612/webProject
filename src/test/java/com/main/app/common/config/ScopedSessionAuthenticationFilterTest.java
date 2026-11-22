package com.main.app.common.config;

import com.main.app.common.auth.PermissionService;
import com.main.app.common.auth.UserMapper;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ScopedSessionAuthenticationFilterTest {
    private final UserMapper users = mock(UserMapper.class);
    private final PermissionService permissions = mock(PermissionService.class);
    private final TenantDomainService domains = mock(TenantDomainService.class);
    private final TenantScope a = new TenantScope(101, 1);
    private final TenantScope b = new TenantScope(101, 2);
    private final SessionAuthenticationFilter filter = new SessionAuthenticationFilter(users, permissions, domains, new ObjectMapper(), 0);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsSessionAndRecoveryStateOnAnotherBranch() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/auth/check");
        request.setServerName("b.example.test");
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, a);
        request.getSession().setAttribute("auth.findPassword.verified", true);
        when(domains.requireRequestScope(request)).thenReturn(b);
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("\"success\":false", "\"statusCode\":403");
        assertThat(chain.getRequest()).isNull();
        verifyNoInteractions(users, permissions);
    }

    @Test
    void invalidatesUnscopedLegacyLoginAndRecoverySessions() throws Exception {
        for (String key : List.of("userId", "auth.findPassword.verified")) {
            var request = new MockHttpServletRequest("GET", "/api/auth/check");
            var session = request.getSession();
            session.setAttribute(key, "legacy");
            filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
            assertThat(request.getSession(false)).isNull();
        }
        verifyNoInteractions(users, permissions);
    }

    @Test
    void authenticatesOnlyWithTheBoundScope() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/auth/check");
        request.setServerName("a.example.test");
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, a);
        request.getSession().setAttribute("userId", "same");
        when(domains.requireRequestScope(request)).thenReturn(a);
        var user = new UserDto();
        user.setStatus("A");
        user.setUseYn("Y");
        when(users.selectUserByUserId(a, "same")).thenReturn(user);
        when(permissions.getUserRoleIds(a, "same")).thenReturn(List.of("USER"));
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("same");
        verify(users).selectUserByUserId(a, "same");
    }

    @Test
    void cachedRolesDoNotDelayAccountOrServiceRevocation() throws Exception {
        var cachedFilter = new SessionAuthenticationFilter(users, permissions, domains, new ObjectMapper(), 60000);
        var first = new MockHttpServletRequest("GET", "/api/auth/check");
        first.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, a);
        first.getSession().setAttribute("userId", "same");
        when(domains.requireRequestScope(any())).thenReturn(a);
        var user = new UserDto();
        user.setUseYn("Y");
        user.setErpYn("Y");
        when(users.selectUserByUserId(a, "same")).thenReturn(user);
        when(permissions.getUserRoleIds(a, "same")).thenReturn(List.of("USER"));
        cachedFilter.doFilter(first, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").contains("SERVICE_ERP");
        SecurityContextHolder.clearContext();
        var second = new MockHttpServletRequest("GET", "/api/auth/check");
        second.setSession((org.springframework.mock.web.MockHttpSession) first.getSession(false));
        user.setErpYn("N");
        cachedFilter.doFilter(second, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").doesNotContain("SERVICE_ERP");
        SecurityContextHolder.clearContext();
        var third = new MockHttpServletRequest("GET", "/api/auth/check");
        third.setSession((org.springframework.mock.web.MockHttpSession) second.getSession(false));
        user.setUseYn("N");
        cachedFilter.doFilter(third, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(third.getSession(false)).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(users, times(3)).selectUserByUserId(a, "same");
        verify(permissions, times(1)).getUserRoleIds(a, "same");
    }
}
