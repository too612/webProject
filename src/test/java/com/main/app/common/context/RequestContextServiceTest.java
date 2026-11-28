package com.main.app.common.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.util.List;

import com.main.app.common.context.RequestContextMapper.ContextUser;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

class RequestContextServiceTest {
    private final TenantScope first = new TenantScope(1, 2);
    private final TenantScope second = new TenantScope(1, 3);
    private final TenantDomainService domains = mock(TenantDomainService.class);
    private final RequestContextMapper users = mock(RequestContextMapper.class);
    private final RequestContextService service = new RequestContextService(domains, users);

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void publicScopeDoesNotRequireUser() {
        when(domains.requireCurrentScope()).thenReturn(first);
        assertThat(service.scope()).isEqualTo(first);
        verifyNoInteractions(users);
    }

    @Test
    void authenticatedContextIsIsolatedBetweenRequests() {
        when(domains.requireCurrentScope()).thenReturn(first, second);
        when(users.selectContextUser(first, "one")).thenReturn(new ContextUser("one", "EMP-1"));
        when(users.selectContextUser(second, "two")).thenReturn(new ContextUser("two", null));
        setRequest(first, first, "one", "192.0.2.1");

        var firstContext = service.current();
        assertThat(firstContext).isEqualTo(new RequestContext(first, "one", "192.0.2.1", "EMP-1"));
        assertThat(firstContext.toString()).doesNotContain("one", "192.0.2.1", "EMP-1");

        setRequest(second, second, "two", "192.0.2.2");
        assertThat(service.current()).isEqualTo(new RequestContext(second, "two", "192.0.2.2", null));
    }

    @Test
    void currentRequiresARequestAndAuthenticatedMatchingScope() {
        assertThatThrownBy(service::current).isInstanceOf(IllegalStateException.class);
        when(domains.requireCurrentScope()).thenReturn(first);

        setRequest(first, null, null, "192.0.2.1");
        assertThatThrownBy(service::current).isInstanceOf(ResponseStatusException.class).hasMessageContaining("401");

        setRequest(first, second, "one", "192.0.2.1");
        assertThatThrownBy(service::current).isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        verifyNoInteractions(users);
    }

    @Test
    void currentCachesOnlyWithinTheRequestAndRechecksSessionIdentity() {
        when(domains.requireCurrentScope()).thenReturn(first);
        when(users.selectContextUser(first, "one")).thenReturn(new ContextUser("one", "EMP-1"), new ContextUser("one", "EMP-2"));
        when(users.selectContextUser(first, "two")).thenReturn(new ContextUser("two", "EMP-3"));
        setRequest(first, first, "one", "192.0.2.1");

        assertThat(service.current().employeeNo()).isEqualTo("EMP-1");
        assertThat(service.current().employeeNo()).isEqualTo("EMP-1");
        verify(users, times(1)).selectContextUser(first, "one");

        var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        request.getSession(false).setAttribute("userId", "two");
        assertThat(service.current().employeeNo()).isEqualTo("EMP-3");
        request.getSession(false).setAttribute(TenantRequestFilter.SESSION_SCOPE, second);
        assertThatThrownBy(service::current).isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");

        setRequest(first, first, "one", "192.0.2.2");
        assertThat(service.current().employeeNo()).isEqualTo("EMP-2");
        verify(users, times(2)).selectContextUser(first, "one");
    }

    @Test
    void currentRejectsAnUnavailableUser() {
        when(domains.requireCurrentScope()).thenReturn(first);
        setRequest(first, first, "missing", "192.0.2.1");
        assertThatThrownBy(service::current).isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
    }

    @Test
    void mapperBindsEmployeeNoAtTheRootIncludingNull() throws Exception {
        var configuration = new Configuration();
        var parameter = new ParameterMapping.Builder(configuration, "ctxEmployeeNo", String.class)
                .jdbcType(JdbcType.VARCHAR).build();
        var sql = new StaticSqlSource(configuration, "SELECT ?", List.of(parameter));
        var statement = new MappedStatement.Builder(configuration, "employeeNo", sql, SqlCommandType.SELECT).build();
        var withEmployee = new TestCommand(new RequestContext(first, "one", "192.0.2.1", "EMP-1"));
        var withoutEmployee = new TestCommand(new RequestContext(second, "two", "192.0.2.2", null));
        var firstJdbc = mock(PreparedStatement.class);
        var secondJdbc = mock(PreparedStatement.class);

        configuration.newParameterHandler(statement, withEmployee, statement.getBoundSql(withEmployee)).setParameters(firstJdbc);
        configuration.newParameterHandler(statement, withoutEmployee, statement.getBoundSql(withoutEmployee)).setParameters(secondJdbc);

        verify(firstJdbc).setString(1, "EMP-1");
        verify(secondJdbc).setNull(1, Types.VARCHAR);
    }

    private void setRequest(TenantScope requestScope, TenantScope sessionScope, String userId, String ip) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, requestScope);
        if (userId != null) {
            request.getSession().setAttribute("userId", userId);
            request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, sessionScope);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    record TestCommand(RequestContext context) implements MapperContext {}
}
