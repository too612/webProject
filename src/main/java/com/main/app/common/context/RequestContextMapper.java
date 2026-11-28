package com.main.app.common.context;

import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RequestContextMapper {
    ContextUser selectContextUser(@Param("scope") TenantScope scope, @Param("userId") String userId);

    record ContextUser(String userId, String employeeNo) {}
}
