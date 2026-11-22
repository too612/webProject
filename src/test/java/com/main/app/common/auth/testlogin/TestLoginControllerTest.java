package com.main.app.common.auth.testlogin;

import java.util.Map;
import java.util.List;

import com.main.app.common.auth.PermissionService;
import com.main.app.common.auth.UserMapper;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.tenant.TenantDomainMapper;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class TestLoginControllerTest {
    @Test
    void paginationUsesFilteredCountsAndClampsOutOfRangePages() {
        var mapper = mock(TestLoginMapper.class);
        var domains = mock(TenantDomainService.class);
        var controller = new TestLoginController(mock(LocalTestLoginGuard.class), mapper,
                mock(TenantDomainMapper.class), domains, mock(UserMapper.class), mock(PermissionService.class));
        var request = new MockHttpServletRequest();
        when(mapper.countCorps("church", "example")).thenReturn(31L);
        when(mapper.selectCorps("church", "example", 30L)).thenReturn(List.of(
                new TestLoginMapper.Corp("101", "2", "example", "church")));
        var corps = controller.corps(request, " church ", " example ", 99).getData();
        assertThat(corps.page()).isEqualTo(1);
        assertThat(corps.totalCount()).isEqualTo(31);
        assertThat(corps.pageSize()).isEqualTo(30);
        assertThat(corps.hasMore()).isFalse();
        assertThat(corps.items()).hasSize(1);
        assertThatThrownBy(() -> controller.corps(request, "", "", -1))
                .isInstanceOf(ResponseStatusException.class);

        var scope = new TenantScope(101, 2);
        request.getSession().setAttribute(TenantDomainService.LOCAL_TEST_SCOPE, scope);
        when(domains.requireRequestScope(request)).thenReturn(scope);
        when(mapper.countUsers(scope, "name", "department")).thenReturn(30L);
        var users = controller.users(request, " name ", " department ", 0).getData();
        assertThat(users.totalCount()).isEqualTo(30);
        assertThat(users.hasMore()).isFalse();
        verify(mapper).selectUsers(scope, "name", "department", 0);
    }

    @Test
    void productionDoesNotRegisterControllerEvenWithFlagSet() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("prod");
            context.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", Map.of("app.test-login.enabled", "true")));
            context.register(TestLoginController.class);
            context.refresh();
            assertThat(context.getBeansOfType(TestLoginController.class)).isEmpty();
        }
    }

    @Test
    void scopeSelectionReplacesTheOldSessionAndRequiresActiveScope() {
        var domains = mock(TenantDomainMapper.class);
        var guard = mock(LocalTestLoginGuard.class);
        var controller = new TestLoginController(guard, mock(TestLoginMapper.class), domains,
                mock(TenantDomainService.class), mock(UserMapper.class), mock(PermissionService.class));
        var scope = new TenantScope(101, 2);
        when(domains.selectActiveScope(scope)).thenReturn(scope);
        var request = new MockHttpServletRequest();
        var old = request.getSession();
        old.setAttribute("userId", "old-user");
        controller.selectScope(request, new TestLoginController.ScopeRequest("101", "2"));
        assertThat(request.getSession(false)).isNotSameAs(old);
        assertThat(request.getSession().getAttribute("userId")).isNull();
        assertThat(request.getSession().getAttribute(TenantRequestFilter.SESSION_SCOPE)).isEqualTo(scope);
        assertThat(request.getSession().getAttribute(TenantDomainService.LOCAL_TEST_SCOPE)).isEqualTo(scope);
        assertThatThrownBy(() -> controller.selectScope(request, new TestLoginController.ScopeRequest("101", "3")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void loginUsesSelectedScopeAndRejectsInactiveAccounts() {
        var domains = mock(TenantDomainService.class);
        var users = mock(UserMapper.class);
        var permissions = mock(PermissionService.class);
        var controller = new TestLoginController(mock(LocalTestLoginGuard.class), mock(TestLoginMapper.class),
                mock(TenantDomainMapper.class), domains, users, permissions);
        var scope = new TenantScope(101, 2);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(TenantDomainService.LOCAL_TEST_SCOPE, scope);
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);
        when(domains.requireRequestScope(request)).thenReturn(scope);
        var user = new UserDto();
        user.setUserId("tester");
        user.setUserName("Tester");
        user.setStatus("I");
        user.setUseYn("N");
        when(users.selectUserByUserId(scope, "tester")).thenReturn(user);
        assertThatThrownBy(() -> controller.login(request, new TestLoginController.LoginRequest("tester")))
                .isInstanceOf(ResponseStatusException.class);
        user.setStatus("A");
        user.setUseYn("Y");
        when(permissions.getEffectivePermissions("tester")).thenThrow(new IllegalStateException("permissions unavailable"));
        assertThatThrownBy(() -> controller.login(request, new TestLoginController.LoginRequest("tester")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(request.getSession().getAttribute("userId")).isNull();
        doReturn(Map.of("permissions", Map.of())).when(permissions).getEffectivePermissions("tester");
        controller.login(request, new TestLoginController.LoginRequest("tester"));
        assertThat(request.getSession().getAttribute("userId")).isEqualTo("tester");
        verify(users, times(3)).selectUserByUserId(scope, "tester");
    }
}
