package com.main.app.common.corp;

import com.main.app.common.corp.dto.CorpDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CorpMapper {

    CorpDto selectCorpInfo(@Param("scope") TenantScope scope, @Param("sessIp") String sessIp);
}