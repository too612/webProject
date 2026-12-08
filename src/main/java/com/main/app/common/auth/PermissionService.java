package com.main.app.common.auth;

import com.main.app.common.auth.dto.PermissionRequest;
import com.main.app.common.context.RequestContextService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.IntSupplier;

@Service
@RequiredArgsConstructor
public class PermissionService {
    private static final List<String> CATALOGS = List.of(
            "program", "role", "program-action", "role-action", "user-action", "user-role");
    private final PermissionMapper permissionMapper;
    private final TenantDomainService tenantDomains;
    private final RequestContextService requestContexts;

    private record Actor(TenantScope scope, String userId, String auditId) {}
    private record Target(String kind, String programId, String roleId, String userId, String actionCode) {
        String key() {
            return String.join("/", kind, programId == null ? "" : programId, roleId == null ? "" : roleId,
                    userId == null ? "" : userId, actionCode == null ? "" : actionCode);
        }
    }

    public List<String> getUserRoleIds(String userId) {
        return getUserRoleIds(tenantDomains.requireCurrentScope(), userId);
    }

    public List<String> getUserRoleIds(TenantScope scope, String userId) {
        if (userId == null || userId.isBlank()) return List.of();
        return permissionMapper.selectRoleIdsByUserId(scope, userId);
    }

    public Map<String, Object> getEffectivePermissions(String userId) {
        if (userId == null || userId.isBlank()) return Map.of("roles", List.of(), "permissions", Map.of());
        TenantScope scope = tenantDomains.requireCurrentScope();
        return Map.of("roles", getUserRoleIds(scope, userId), "permissions", permissions(scope, userId));
    }

    private Map<String, Map<String, Object>> permissions(TenantScope scope, String userId) {
        Map<String, TreeSet<String>> actions = new LinkedHashMap<>();
        for (var permission : permissionMapper.selectEffectivePermissionsByUserId(scope, userId)) {
            if (permission.getProgramId() == null || permission.getActionCode() == null) {
                throw new IllegalStateException("권한 조회 결과의 프로그램·액션 식별자가 없습니다.");
            }
            actions.computeIfAbsent(permission.getProgramId(), ignored -> new TreeSet<>()).add(permission.getActionCode());
        }
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        actions.forEach((programId, allowed) -> result.put(programId, permissionEntry(programId, allowed)));
        return result;
    }

    private Map<String, Object> permissionEntry(String programId, java.util.Set<String> actions) {
        return Map.of("programId", programId, "actions", List.copyOf(actions),
                "canRead", actions.contains("READ"), "canWrite", actions.contains("CREATE"),
                "canUpdate", actions.contains("UPDATE"), "canDelete", actions.contains("DELETE"),
                "isOpen", !actions.isEmpty());
    }

    public Map<String, Object> getProgramPermission(String programId) {
        identifier(programId, 50);
        Actor actor = requireActor();
        return permissions(actor.scope(), actor.userId()).getOrDefault(programId, permissionEntry(programId, java.util.Set.of()));
    }

    public void requirePermission(String programId, String... actionCodes) {
        Actor actor = requireActor();
        var requiredActions = java.util.Set.of(actionCodes);
        boolean allowed = permissionMapper.selectEffectivePermissionsByUserId(actor.scope(), actor.userId()).stream()
                .anyMatch(permission -> programId.equals(permission.getProgramId()) && requiredActions.contains(permission.getActionCode()));
        if (!allowed) throw forbidden();
    }

    public List<Map<String, Object>> getCatalog(String kind) {
        if (!CATALOGS.contains(kind)) throw new IllegalArgumentException("알 수 없는 권한 관리 구분입니다.");
        Actor actor = requireActor();
        requireAdmin(actor);
        return permissionMapper.selectCatalog(actor.scope(), kind);
    }

    public List<Map<String, Object>> getAssignableRoles() {
        Actor actor = requireActor();
        return permissionMapper.selectAssignableRoles(actor.scope(), actor.userId());
    }

    public List<Map<String, Object>> getHistory(Long beforeId, int limit) {
        if (limit < 1 || limit > 100 || beforeId != null && beforeId <= 0) {
            throw new IllegalArgumentException("이력 조회 범위가 올바르지 않습니다.");
        }
        Actor actor = requireActor();
        requireAdmin(actor);
        return permissionMapper.selectHistory(actor.scope(), beforeId, limit);
    }

    @Transactional
    public void setProgram(String id, PermissionRequest.Program data) {
        identifier(id, 50);
        text(data.programName(), 200);
        text(data.categoryCode(), 20);
        flag(data.active());
        optionalText(data.description(), 4000);
        if (data.routePath() != null && (!data.routePath().startsWith("/") || data.routePath().startsWith("//")
                || data.routePath().contains("\\") || data.routePath().length() > 500)) {
            throw new IllegalArgumentException("프로그램 경로는 사이트 내부 URL이어야 합니다.");
        }
        Actor actor = administratorForChange();
        change(actor, new Target("program", id, null, null, null), data.reason(),
                () -> permissionMapper.setProgram(actor.scope(), id, data, actor.auditId()));
    }

    @Transactional
    public void setRole(String id, PermissionRequest.Role data) {
        identifier(id, 30);
        text(data.roleName(), 100);
        flag(data.active());
        flag(data.permissionAdmin());
        flag(data.assignChildren());
        optionalText(data.description(), 4000);
        if (data.parentRoleId() != null) identifier(data.parentRoleId(), 30);
        Actor actor = administratorForChange();
        validateHierarchy(actor.scope(), id, data.parentRoleId());
        change(actor, new Target("role", null, id, null, null), data.reason(),
                () -> permissionMapper.setRole(actor.scope(), id, data, actor.auditId()));
    }

    @Transactional
    public void setProgramAction(String programId, String actionCode, PermissionRequest.ProgramAction data) {
        identifier(programId, 50);
        action(actionCode);
        text(data.actionName(), 100);
        flag(data.active());
        Actor actor = administratorForChange();
        requireExisting(actor.scope(), "program", programId, null);
        change(actor, new Target("program-action", programId, null, null, actionCode), data.reason(),
                () -> permissionMapper.setProgramAction(actor.scope(), programId, actionCode, data, actor.auditId()));
    }

    @Transactional
    public void setRoleAction(String roleId, String programId, String actionCode, PermissionRequest.Grant data) {
        identifier(roleId, 30);
        identifier(programId, 50);
        action(actionCode);
        flag(data.allowed());
        Actor actor = administratorForChange();
        requireExisting(actor.scope(), "role", null, roleId);
        requireGrantAction(actor.scope(), programId, actionCode, data.allowed());
        change(actor, new Target("role-action", programId, roleId, null, actionCode), data.reason(),
                () -> permissionMapper.setRoleAction(actor.scope(), roleId, programId, actionCode, data.allowed(), actor.auditId()));
    }

    @Transactional
    public void setUserAction(String userId, String programId, String actionCode, PermissionRequest.Grant data) {
        text(userId, 20);
        identifier(programId, 50);
        action(actionCode);
        flag(data.allowed());
        Actor actor = administratorForChange();
        requireTargetUser(actor.scope(), userId, data.allowed());
        requireGrantAction(actor.scope(), programId, actionCode, data.allowed());
        change(actor, new Target("user-action", programId, null, userId, actionCode), data.reason(),
                () -> permissionMapper.setUserAction(actor.scope(), userId, programId, actionCode, data.allowed(), actor.auditId()));
    }

    @Transactional
    public void setUserRole(String userId, String roleId, PermissionRequest.Assignment data) {
        text(userId, 20);
        identifier(roleId, 30);
        flag(data.active());
        Actor actor = actorForChange();
        boolean administrator = permissionMapper.selectPermissionAdmin(actor.scope(), actor.userId());
        if (!administrator && (!data.active() || actor.userId().equals(userId)
                || !permissionMapper.canAssignRole(actor.scope(), actor.userId(), roleId))) {
            throw forbidden();
        }
        requireTargetUser(actor.scope(), userId, data.active());
        requireExisting(actor.scope(), "role", null, roleId);
        // A delegated grant must never overwrite an existing assignment, even one that is inactive.
        if (!administrator && state(actor.scope(), new Target("user-role", null, roleId, userId, null)) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "기존 역할 연결의 변경은 중앙 권한관리자만 가능합니다.");
        }
        change(actor, new Target("user-role", null, roleId, userId, null), data.reason(),
                () -> permissionMapper.setUserRole(actor.scope(), userId, roleId, data.active(), actor.auditId()));
    }

    private Actor requireActor() {
        var context = requestContexts.current();
        TenantScope scope = context.scope();
        Long seq = permissionMapper.selectActiveUserSeq(scope, context.actorId());
        if (seq == null) throw forbidden();
        return new Actor(scope, context.actorId(), "user:" + seq);
    }

    private Actor actorForChange() {
        Actor actor = requireActor();
        if (permissionMapper.lockScope(actor.scope()) == null) throw forbidden();
        // Recheck after the branch lock: a concurrent transaction may have revoked the actor.
        return requireActor();
    }

    private Actor administratorForChange() {
        Actor actor = actorForChange();
        requireAdmin(actor);
        return actor;
    }

    private void requireAdmin(Actor actor) {
        if (!permissionMapper.selectPermissionAdmin(actor.scope(), actor.userId())) throw forbidden();
    }

    private void requireTargetUser(TenantScope scope, String userId, boolean granting) {
        Long seq = granting ? permissionMapper.selectActiveUserSeq(scope, userId) : permissionMapper.selectTargetUserSeq(scope, userId);
        if (seq == null) {
            throw new IllegalArgumentException("현재 사업장의 사용자를 지정해야 하며, 부여 대상은 활성 계정이어야 합니다.");
        }
    }

    private void requireExisting(TenantScope scope, String kind, String programId, String roleId) {
        boolean exists = permissionMapper.selectCatalog(scope, kind).stream()
                .anyMatch(row -> kind.equals("program") ? programId.equals(row.get("programId")) : roleId.equals(row.get("roleId")));
        if (!exists) throw new IllegalArgumentException("현재 사업장에 등록된 프로그램·역할을 지정해야 합니다.");
    }

    private void requireGrantAction(TenantScope scope, String programId, String actionCode, boolean allowed) {
        if (allowed && !permissionMapper.selectSupportedAction(scope, programId, actionCode)) {
            throw new IllegalArgumentException("프로그램이 지원하지 않거나 비활성화된 액션은 부여할 수 없습니다.");
        }
        if (!allowed && state(scope, new Target("program-action", programId, null, null, actionCode)) == null) {
            throw new IllegalArgumentException("프로그램에 등록된 액션을 지정해야 합니다.");
        }
    }

    private void validateHierarchy(TenantScope scope, String id, String parentId) {
        Map<String, String> parents = new HashMap<>();
        for (var row : permissionMapper.selectRoleHierarchy(scope)) {
            if (row.get("roleId") instanceof String roleId) {
                parents.put(roleId, row.get("parentRoleId") instanceof String parent ? parent : null);
            }
        }
        if (parentId != null && !parents.containsKey(parentId)) {
            throw new IllegalArgumentException("같은 사업장의 상위 역할을 지정해야 합니다.");
        }
        parents.put(id, parentId);
        var visited = new HashSet<String>();
        for (String cursor = id; cursor != null; cursor = parents.get(cursor)) {
            if (!visited.add(cursor)) throw new IllegalArgumentException("역할 계층은 순환할 수 없습니다.");
        }
    }

    private String state(TenantScope scope, Target target) {
        return permissionMapper.selectState(scope, target.kind(), target.programId(), target.roleId(), target.userId(), target.actionCode());
    }

    private void change(Actor actor, Target target, String reason, IntSupplier write) {
        text(reason, 500);
        String before = state(actor.scope(), target);
        if (write.getAsInt() != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "삭제되었거나 변경할 수 없는 권한 정보입니다.");
        if (permissionMapper.countPermissionAdmins(actor.scope()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "마지막 중앙 권한관리자는 해제할 수 없습니다.");
        }
        String after = state(actor.scope(), target);
        if (after == null) throw new IllegalStateException("권한 변경 후 상태를 조회하지 못했습니다.");
        if (permissionMapper.insertHistory(actor.scope(), target.kind(), target.key(), before,
                after, reason, actor.auditId()) != 1) {
            throw new IllegalStateException("권한 변경 이력을 저장하지 못했습니다.");
        }
    }

    private static void identifier(String value, int maxLength) {
        text(value, maxLength);
        if (!value.matches("[A-Za-z][A-Za-z0-9_]*")) throw new IllegalArgumentException("식별자는 영문·숫자·밑줄만 사용할 수 있습니다.");
    }

    private static void action(String value) {
        identifier(value, 40);
        if (!value.matches("[A-Z][A-Z0-9_]*")) throw new IllegalArgumentException("액션 코드는 영문 대문자로 지정해야 합니다.");
    }

    private static void text(String value, int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength || !value.equals(value.trim())
                || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("필수 값의 길이·형식이 올바르지 않습니다.");
        }
    }

    private static void optionalText(String value, int maxLength) {
        if (value != null && value.length() > maxLength) throw new IllegalArgumentException("설명 길이를 초과했습니다.");
    }

    private static void flag(Boolean value) {
        if (value == null) throw new IllegalArgumentException("권한·사용 여부를 명시해야 합니다.");
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "접근 권한이 없습니다.");
    }
}
