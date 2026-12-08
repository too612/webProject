package com.main.app.common.auth;

import com.main.app.common.auth.dto.UserPermissionDto;
import com.main.app.common.auth.dto.PermissionRequest;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface PermissionMapper {

    List<String> selectRoleIdsByUserId(@Param("scope") TenantScope scope, @Param("userId") String userId);

    List<UserPermissionDto> selectEffectivePermissionsByUserId(@Param("scope") TenantScope scope, @Param("userId") String userId);

    Long selectActiveUserSeq(@Param("scope") TenantScope scope, @Param("userId") String userId);

    Long selectTargetUserSeq(@Param("scope") TenantScope scope, @Param("userId") String userId);

    boolean selectPermissionAdmin(@Param("scope") TenantScope scope, @Param("userId") String userId);

    Long lockScope(@Param("scope") TenantScope scope);

    int countPermissionAdmins(@Param("scope") TenantScope scope);

    List<Map<String, Object>> selectCatalog(@Param("scope") TenantScope scope, @Param("kind") String kind);

    List<Map<String, Object>> selectAssignableRoles(@Param("scope") TenantScope scope, @Param("userId") String userId);

    boolean canAssignRole(@Param("scope") TenantScope scope, @Param("userId") String userId,
            @Param("roleId") String roleId);

    String selectState(@Param("scope") TenantScope scope, @Param("kind") String kind,
            @Param("programId") String programId, @Param("roleId") String roleId,
            @Param("userId") String userId, @Param("actionCode") String actionCode);

    List<Map<String, Object>> selectRoleHierarchy(@Param("scope") TenantScope scope);

    boolean selectSupportedAction(@Param("scope") TenantScope scope, @Param("programId") String programId,
            @Param("actionCode") String actionCode);

    int setProgram(@Param("scope") TenantScope scope, @Param("id") String id,
            @Param("data") PermissionRequest.Program data, @Param("actor") String actor);

    int setRole(@Param("scope") TenantScope scope, @Param("id") String id,
            @Param("data") PermissionRequest.Role data, @Param("actor") String actor);

    int setProgramAction(@Param("scope") TenantScope scope, @Param("programId") String programId,
            @Param("actionCode") String actionCode, @Param("data") PermissionRequest.ProgramAction data,
            @Param("actor") String actor);

    int setRoleAction(@Param("scope") TenantScope scope, @Param("roleId") String roleId,
            @Param("programId") String programId, @Param("actionCode") String actionCode,
            @Param("allowed") boolean allowed, @Param("actor") String actor);

    int setUserAction(@Param("scope") TenantScope scope, @Param("userId") String userId,
            @Param("programId") String programId, @Param("actionCode") String actionCode,
            @Param("allowed") boolean allowed, @Param("actor") String actor);

    int setUserRole(@Param("scope") TenantScope scope, @Param("userId") String userId,
            @Param("roleId") String roleId, @Param("active") boolean active, @Param("actor") String actor);

    int insertHistory(@Param("scope") TenantScope scope, @Param("kind") String kind,
            @Param("resourceKey") String resourceKey, @Param("before") String before,
            @Param("after") String after, @Param("reason") String reason, @Param("actor") String actor);

    List<Map<String, Object>> selectHistory(@Param("scope") TenantScope scope,
            @Param("beforeId") Long beforeId, @Param("limit") int limit);
}
