package com.main.app.common.tenant;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TenantDomainServiceTest {
    private final TenantDomainMapper mapper = mock(TenantDomainMapper.class);
    private final TenantDomainService service = new TenantDomainService(mapper);

    @org.junit.jupiter.api.AfterEach
    void clearRequest() {
        org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void currentRequestReusesResolvedScopeAndOtherwiseRequiresMappedHostname() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setServerName("EXAMPLE.TEST");
        var scope = new TenantScope(101, 2);
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                new org.springframework.web.context.request.ServletRequestAttributes(request));
        request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, scope);
        assertThat(service.requireCurrentScope()).isEqualTo(scope);
        verifyNoInteractions(mapper);
        request.removeAttribute(TenantRequestFilter.REQUEST_SCOPE);
        when(mapper.selectActiveScopeByDomain("example.test")).thenReturn(scope);
        assertThat(service.requireCurrentScope()).isEqualTo(scope);
        assertThat(service.requireCurrentScope()).isEqualTo(scope);
        verify(mapper).selectActiveScopeByDomain("example.test");
        request.removeAttribute(TenantRequestFilter.REQUEST_SCOPE);
        request.setServerName("unknown.example.test");
        assertThatThrownBy(service::requireCurrentScope)
                .isInstanceOf(TenantDomainService.UnmappedDomainException.class);
    }

    @Test
    void currentScopeNeverDefaultsOutsideHttpRequests() {
        org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
        assertThatThrownBy(service::requireCurrentScope).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    void normalizesAsciiHostnameBeforeLookup() {
        var scope = new TenantScope(1, 2);
        when(mapper.selectActiveScopeByDomain("xn--example-9d0b.test")).thenReturn(scope);

        assertThat(service.resolve("XN--EXAMPLE-9D0B.TEST.")).contains(scope);
        verify(mapper).selectActiveScopeByDomain("xn--example-9d0b.test");
    }

    @Test
    void unknownHostnameHasNoScope() {
        assertThat(service.resolve("unknown.example.test")).isEmpty();
    }

    @Test
    void rejectsMalformedHostnameWithoutQueryingDatabase() {
        for (String hostname : new String[] {
                null, "", ".example.test", "example.test..", " example.test",
                "example.test:443", "*.example.test", "한글.test", "\u212A.example.test",
                "a".repeat(64) + ".test", "a.".repeat(127) + "ab"
        }) {
            assertThatThrownBy(() -> service.resolve(hostname)).isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(mapper);
    }

    @Test
    void propagatesDatabaseFailures() {
        when(mapper.selectActiveScopeByDomain("example.test")).thenThrow(new IllegalStateException("database failure"));

        assertThatThrownBy(() -> service.resolve("example.test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database failure");
    }

    @Test
    void scopeRequiresValidTenantAndBranchIdentifiers() {
        assertThatThrownBy(() -> new TenantScope(0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TenantScope(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scopeMapperAccessorsDoNotChangeItsJsonRepresentation() {
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(new TenantScope(1, 2)));
        assertThat(json.size()).isEqualTo(2);
        assertThat(json.get("tenantId").asLong()).isEqualTo(1);
        assertThat(json.get("branchId").asLong()).isEqualTo(2);
    }

    @Test
    void localScopeIsUsedOnlyForAllowedRequestsAndActiveCorp() {
        var guard = mock(com.main.app.common.auth.testlogin.LocalTestLoginGuard.class);
        var serviceWithLocal = new TenantDomainService(mapper, guard);
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setServerName("example.test");
        var scope = new TenantScope(101, 2);
        request.getSession().setAttribute(TenantDomainService.LOCAL_TEST_SCOPE, scope);
        when(guard.permits(request)).thenReturn(true);
        when(mapper.selectActiveScope(scope)).thenReturn(scope);
        assertThat(serviceWithLocal.requireRequestScope(request)).isEqualTo(scope);
        when(mapper.selectActiveScope(scope)).thenReturn(null);
        assertThatThrownBy(() -> serviceWithLocal.requireRequestScope(request))
                .isInstanceOf(TenantDomainService.UnmappedDomainException.class);
        when(guard.permits(request)).thenReturn(false);
        var mapped = new TenantScope(102, 1);
        when(mapper.selectActiveScopeByDomain("example.test")).thenReturn(mapped);
        assertThat(serviceWithLocal.requireRequestScope(request)).isEqualTo(mapped);
    }
}
