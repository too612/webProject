package com.main.app.common.auth;

import com.main.app.common.auth.dto.UserPermissionDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PermissionMapper {

    List<String> selectRoleIdsByUserId(@Param("scope") TenantScope scope, @Param("userId") String userId);

    List<UserPermissionDto> selectEffectivePermissionsByUserId(@Param("scope") TenantScope scope, @Param("userId") String userId);
}
