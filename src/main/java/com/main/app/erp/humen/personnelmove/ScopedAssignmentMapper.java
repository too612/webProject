package com.main.app.erp.humen.personnelmove;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.personnelmove.dto.ScopedAssignmentDto;

@Mapper
public interface ScopedAssignmentMapper {
    ScopedAssignmentDto getInfo(@Param("scope") TenantScope scope, @Param("key") String key);

    List<ScopedAssignmentDto> selectTargetAssignments(@Param("scope") TenantScope scope,
            @Param("personKey") String personKey, @Param("concurrentKey") String concurrentKey);

    int setCreate(@Param("scope") TenantScope scope, @Param("row") ScopedAssignmentDto row,
            @Param("actor") String actor, @Param("ip") String ip);

    int setUpdate(@Param("scope") TenantScope scope, @Param("row") ScopedAssignmentDto row,
            @Param("actor") String actor, @Param("ip") String ip);

    int delRemove(@Param("scope") TenantScope scope, @Param("key") String key, @Param("version") long version,
            @Param("reason") String reason, @Param("actor") String actor, @Param("ip") String ip);

    int applyConcurrent(@Param("scope") TenantScope scope, @Param("personKey") String personKey,
            @Param("concurrentKey") String concurrentKey, @Param("today") LocalDate today,
            @Param("actor") String actor, @Param("ip") String ip);
}
