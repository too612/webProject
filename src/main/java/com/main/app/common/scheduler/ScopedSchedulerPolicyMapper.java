package com.main.app.common.scheduler;

import java.time.OffsetDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;

@Mapper
public interface ScopedSchedulerPolicyMapper {
    SchedulerPolicyDecision evaluate(@Param("scope") TenantScope scope, @Param("code") String jobCode,
            @Param("now") OffsetDateTime now);

    SchedulerPolicyDecision evaluateBusinessHold(@Param("scope") TenantScope scope, @Param("code") String businessCode,
            @Param("now") OffsetDateTime now);
}
