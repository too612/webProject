package com.main.app.common.auth;

import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class UserServiceScopedTest {
    @Test
    void expiredLockNeverReactivatesAnAdministrativelyDisabledAccount() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var encoder = mock(PasswordEncoder.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireCurrentScope()).thenReturn(scope);
        var user = new UserDto();
        user.setUseYn("N");
        user.setLockExpireDt(OffsetDateTime.now().minusMinutes(1));
        when(users.selectUserByUserId(scope, "test")).thenReturn(user);
        var service = new UserService(users, domains, encoder);
        assertThat(service.login("test", "password")).isNull();
        verify(users, never()).updateStatus(any(), anyString(), anyString());
        verify(users, never()).resetLoginFailCnt(any(), anyString());
        verifyNoInteractions(encoder);
    }

    @Test
    void temporaryLockRejectsLoginUntilItsExpiry() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var encoder = mock(PasswordEncoder.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireCurrentScope()).thenReturn(scope);
        var user = new UserDto();
        user.setUseYn("Y");
        user.setPassword("$2a$" + "x".repeat(56));
        user.setLockExpireDt(OffsetDateTime.now().plusMinutes(1));
        when(users.selectUserByUserId(scope, "test")).thenReturn(user);
        var service = new UserService(users, domains, encoder);
        assertThat(service.login("test", "password")).isNull();
        user.setLockExpireDt(OffsetDateTime.now().minusMinutes(1));
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        assertThat(service.login("test", "password")).isSameAs(user);
        verify(users, never()).updateStatus(any(), anyString(), anyString());
        verify(users, times(2)).resetLoginFailCnt(scope, "test");
    }

    @Test
    void currentUserUsesTheVerifiedScopeAndCachesOnlyWithinTheRequest() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireRequestScope(any())).thenReturn(scope);
        var currentUser = new UserDto.CurrentUser(1L, "test", "Name", "user@example.test",
                "01012345678", "A", "EMP", "102-010", "직급", null, null);
        var updatedUser = new UserDto.CurrentUser(1L, "test", "Name", "user@example.test",
                "01087654321", "A", "EMP", "102-010", "직급", null, null);
        when(users.selectCurrentUser(scope, "test")).thenReturn(currentUser, updatedUser);
        var service = new UserService(users, domains, mock(PasswordEncoder.class));
        var request = new MockHttpServletRequest();
        request.setServerName("branch.example.test");
        request.getSession().setAttribute("userId", "test");
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);

        assertThat(service.requireCurrentUser(request)).isSameAs(currentUser);
        assertThat(service.requireCurrentUser(request).phone()).isEqualTo("01012345678");
        verify(users, times(1)).selectCurrentUser(scope, "test");
        verify(domains, times(1)).requireRequestScope(request);

        var nextRequest = new MockHttpServletRequest();
        nextRequest.setServerName("branch.example.test");
        nextRequest.setSession(request.getSession(false));
        assertThat(service.requireCurrentUser(nextRequest).phone()).isEqualTo("01087654321");
        verify(users, times(2)).selectCurrentUser(scope, "test");

        request.getSession().setAttribute("userId", "other");
        var otherUser = new UserDto.CurrentUser(2L, "other", "Other", "other@example.test",
                null, "A", null, null, null, null, null);
        when(users.selectCurrentUser(scope, "other")).thenReturn(otherUser);
        assertThat(service.requireCurrentUser(request)).isSameAs(otherUser);
        verify(users).selectCurrentUser(scope, "other");
    }

    @Test
    void currentUserRejectsAnonymousAndMismatchedSessionsBeforeQuerying() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var service = new UserService(users, domains, mock(PasswordEncoder.class));
        var anonymous = new MockHttpServletRequest();
        assertThatThrownBy(() -> service.requireCurrentUser(anonymous))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(401));
        assertThat(anonymous.getSession(false)).isNull();

        var request = new MockHttpServletRequest();
        request.setServerName("branch.example.test");
        request.getSession().setAttribute("userId", "test");
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, new TenantScope(101, 1));
        when(domains.requireRequestScope(request)).thenReturn(new TenantScope(101, 2));
        assertThatThrownBy(() -> service.requireCurrentUser(request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(403));
        verifyNoInteractions(users);
    }

    @Test
    void currentUserDoesNotReturnAStaleSessionSnapshotWhenAccountIsMissing() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        var request = new MockHttpServletRequest();
        request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, scope);
        request.getSession().setAttribute("userId", "test");
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);
        request.getSession().setAttribute("loginUser", new UserDto());

        assertThatThrownBy(() -> new UserService(users, domains, mock(PasswordEncoder.class)).requireCurrentUser(request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void registrationPropagatesConsentFailureForTransactionRollback() {
        var users = mock(UserMapper.class);
        var domains = mock(TenantDomainService.class);
        var encoder = mock(PasswordEncoder.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(encoder.encode("password")).thenReturn("hash");
        var user = new UserDto();
        user.setUserId("test");
        user.setPassword("password");
        user.setEmail("test@example.test");
        when(users.insertUser(scope, user)).thenReturn(1);
        when(users.selectActiveTermsVersion(scope, "TERMS")).thenReturn(null);

        assertThatThrownBy(() -> new UserService(users, domains, encoder).registerUser(user, null, null))
                .isInstanceOf(IllegalStateException.class);
        verify(users).insertUser(scope, user);
    }
}
