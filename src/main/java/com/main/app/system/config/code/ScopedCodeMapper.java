package com.main.app.system.config.code;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;
import com.main.app.system.config.code.dto.CodeDefinitionDto;

@Mapper
public interface ScopedCodeMapper {
    CodeDefinitionDto getInfo(@Param("scope") TenantScope scope, @Param("code") String code);

    List<CodeDefinitionDto> selectChildren(@Param("scope") TenantScope scope, @Param("parentCode") String parentCode);

    int setCreate(@Param("scope") TenantScope scope, @Param("row") CodeDefinitionDto row,
            @Param("actor") String actor, @Param("ip") String ip);

    int setUpdate(@Param("scope") TenantScope scope, @Param("row") CodeDefinitionDto row,
            @Param("actor") String actor, @Param("ip") String ip);

    int delRemove(@Param("scope") TenantScope scope, @Param("code") String code,
            @Param("actor") String actor, @Param("ip") String ip);
}
