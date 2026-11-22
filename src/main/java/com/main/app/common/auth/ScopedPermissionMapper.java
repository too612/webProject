package com.main.app.common.auth;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.auth.dto.UserPermissionDto;
import com.main.app.common.tenant.TenantScope;

@Mapper
public interface ScopedPermissionMapper {
    List<String> selectRoleIds(@Param("scope") TenantScope scope, @Param("userSeq") long userSeq);

    List<UserPermissionDto> selectPermissions(@Param("scope") TenantScope scope, @Param("userSeq") long userSeq);
}
