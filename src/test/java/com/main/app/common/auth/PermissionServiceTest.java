package com.main.app.common.auth;

import com.main.app.common.auth.dto.PermissionRequest;
import com.main.app.common.auth.dto.UserPermissionDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.context.RequestContextService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PermissionServiceTest {
    private final PermissionMapper mapper = mock(PermissionMapper.class);
    private final TenantDomainService domains = mock(TenantDomainService.class);
    private final TenantScope scope = new TenantScope(101, 2);
    private final RequestContextService contexts = mock(RequestContextService.class);
    private final PermissionService service = new PermissionService(mapper, domains, contexts);

    @BeforeEach
    void authenticate() {
        when(contexts.current()).thenReturn(new RequestContext(scope, "actor", null, null));
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(mapper.selectActiveUserSeq(scope, "actor")).thenReturn(42L);
        when(mapper.selectActiveUserSeq(scope, "target")).thenReturn(43L);
        when(mapper.lockScope(scope)).thenReturn(2L);
        when(mapper.countPermissionAdmins(scope)).thenReturn(1);
        when(mapper.insertHistory(eq(scope), anyString(), anyString(), nullable(String.class),
                nullable(String.class), anyString(), eq("user:42"))).thenReturn(1);
    }

    @Test
    void mergesActionRowsAndPreservesLoginResponseWithoutGrantingUnknownActions() {
        when(mapper.selectEffectivePermissionsByUserId(scope, "actor")).thenReturn(List.of(
                permission("READ"), permission("UPDATE"), permission("READ"), permission("EXPORT_PDF")));
        assertThat(service.getProgramPermission("PROGRAM_PASTOR"))
                .containsEntry("actions", List.of("EXPORT_PDF", "READ", "UPDATE"))
                .containsEntry("canRead", true).containsEntry("canWrite", false);
        service.requirePermission("PROGRAM_PASTOR", "UPDATE");
        assertThatThrownBy(() -> service.requirePermission("PROGRAM_PASTOR", "DELETE"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThat(service.getProgramPermission("UNKNOWN")).containsEntry("actions", List.of());
        when(mapper.selectEffectivePermissionsByUserId(scope, "actor")).thenReturn(List.of());
        assertThatThrownBy(() -> service.requirePermission("PROGRAM_PASTOR", "UPDATE"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void unauthenticatedAndInactiveActorsCannotReadOrChangePermissions() {
        when(contexts.current()).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> service.getProgramPermission("PROGRAM_PASTOR"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("401");
        verifyNoInteractions(mapper);
    }

    @Test
    void delegateMayOnlyCreateAnUnassignedDirectChildMapping() {
        when(mapper.canAssignRole(scope, "actor", "CHILD")).thenReturn(true);
        when(mapper.selectCatalog(scope, "role")).thenReturn(List.of(Map.of("roleId", "CHILD")));
        when(mapper.setUserRole(scope, "target", "CHILD", true, "user:42")).thenReturn(1);
        when(mapper.selectState(scope, "user-role", null, "CHILD", "target", null))
                .thenReturn(null, null, "{\"is_active\":true}");
        service.setUserRole("target", "CHILD", new PermissionRequest.Assignment(true, "New employee"));
        verify(mapper).insertHistory(eq(scope), eq("user-role"), anyString(), isNull(), eq("{\"is_active\":true}"),
                eq("New employee"), eq("user:42"));

        assertThatThrownBy(() -> service.setUserRole("target", "CHILD", new PermissionRequest.Assignment(false, "Revoke")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThatThrownBy(() -> service.setUserRole("actor", "CHILD", new PermissionRequest.Assignment(true, "Self")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThatThrownBy(() -> service.setUserRole("target", "ANCESTOR", new PermissionRequest.Assignment(true, "Escalate")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        when(mapper.selectState(scope, "user-role", null, "CHILD", "target", null)).thenReturn("{\"is_active\":false}");
        assertThatThrownBy(() -> service.setUserRole("target", "CHILD", new PermissionRequest.Assignment(true, "Reactivate")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        verify(mapper, times(1)).setUserRole(any(), anyString(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void unsupportedActionsAndNonAdminChangesAreRejectedBeforeWriting() {
        var request = new PermissionRequest.Grant(true, "New grant");
        assertThatThrownBy(() -> service.setRoleAction("ROLE", "PROGRAM_PASTOR", "UPDATE", request))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        when(mapper.selectPermissionAdmin(scope, "actor")).thenReturn(true);
        when(mapper.selectCatalog(scope, "role")).thenReturn(List.of(Map.of("roleId", "ROLE")));
        assertThatThrownBy(() -> service.setRoleAction("ROLE", "PROGRAM_PASTOR", "UPDATE", request))
                .isInstanceOf(IllegalArgumentException.class);
        verify(mapper, never()).setRoleAction(any(), anyString(), anyString(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void hierarchyMustExistInTheBranchAndCannotBeCyclic() {
        when(mapper.selectPermissionAdmin(scope, "actor")).thenReturn(true);
        when(mapper.selectRoleHierarchy(scope)).thenReturn(List.of(
                Map.of("roleId", "CHILD", "parentRoleId", "PARENT"),
                Map.of("roleId", "PARENT")));
        assertThatThrownBy(() -> service.setRole("PARENT",
                new PermissionRequest.Role("Parent", "CHILD", 0, true, false, true, null, "Cycle")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("순환");
        assertThatThrownBy(() -> service.setRole("PARENT",
                new PermissionRequest.Role("Parent", "OTHER_BRANCH_ROLE", 0, true, false, true, null, "Cross branch")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(mapper, never()).setRole(any(), anyString(), any(), anyString());
    }

    @Test
    void revocationSupportsInactiveTargetsAndRejectsRemovingTheLastCentralAdministrator() {
        when(mapper.selectPermissionAdmin(scope, "actor")).thenReturn(true);
        when(mapper.selectTargetUserSeq(scope, "inactive")).thenReturn(44L);
        when(mapper.selectCatalog(scope, "role")).thenReturn(List.of(Map.of("roleId", "ROLE")));
        when(mapper.setUserRole(scope, "inactive", "ROLE", false, "user:42")).thenReturn(1);
        when(mapper.selectState(scope, "user-role", null, "ROLE", "inactive", null)).thenReturn("{\"is_active\":false}");
        service.setUserRole("inactive", "ROLE", new PermissionRequest.Assignment(false, "Remove old access"));
        when(mapper.countPermissionAdmins(scope)).thenReturn(0);
        assertThatThrownBy(() -> service.setUserRole("inactive", "ROLE", new PermissionRequest.Assignment(false, "Last admin")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
    }

    @Test
    void xmlContainsAllMapperStatementsAndBuildsEveryCatalogQuery() throws Exception {
        var config = new Configuration();
        String resource = "mapper/common/auth/PermissionMapper.xml";
        try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        for (var method : PermissionMapper.class.getDeclaredMethods()) {
            assertThat(config.hasStatement(PermissionMapper.class.getName() + "." + method.getName())).isTrue();
        }
        for (String kind : List.of("program", "role", "program-action", "role-action", "user-action", "user-role")) {
            Map<String, Object> parameters = new java.util.HashMap<>();
            parameters.putAll(Map.of("scope", scope, "kind", kind, "programId", "PROGRAM_PASTOR",
                    "roleId", "ROLE", "userId", "actor", "actionCode", "READ"));
            for (String statement : List.of("selectCatalog", "selectState")) {
                String sql = config.getMappedStatement(PermissionMapper.class.getName() + "." + statement)
                        .getBoundSql(parameters).getSql();
                assertThat(sql).contains("tenant_id", "branch_id").doesNotContain("${");
            }
        }
    }

    private UserPermissionDto permission(String actionCode) {
        var result = new UserPermissionDto();
        result.setProgramId("PROGRAM_PASTOR");
        result.setActionCode(actionCode);
        return result;
    }
}
