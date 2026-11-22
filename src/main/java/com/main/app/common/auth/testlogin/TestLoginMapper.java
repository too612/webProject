package com.main.app.common.auth.testlogin;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;

@Mapper
public interface TestLoginMapper {
    record Corp(String tenantId, String branchId, String domainName, String corpName) {}
    record User(String userId, String userName, String department, String accountState, boolean selectable) {}

    List<Corp> selectCorps(@Param("name") String name, @Param("domain") String domain,
            @Param("offset") long offset);

    long countCorps(@Param("name") String name, @Param("domain") String domain);

    List<User> selectUsers(@Param("scope") TenantScope scope, @Param("name") String name,
            @Param("department") String department, @Param("offset") long offset);

    long countUsers(@Param("scope") TenantScope scope, @Param("name") String name,
            @Param("department") String department);
}
