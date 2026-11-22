package com.main.app.common.tenant;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TenantDomainMapper {
    TenantScope selectActiveScopeByDomain(@Param("domainName") String domainName);

    TenantScope selectActiveScope(@Param("scope") TenantScope scope);
}
