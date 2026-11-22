package com.main.app.common.scheduler;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.scheduler.dto.SchedulerHistoryDto;
import com.main.app.common.scheduler.dto.SchedulerJobDto;
import com.main.app.common.tenant.TenantScope;

@Mapper
public interface ScopedSchedulerExecutionMapper {
    int setAcquireLock(@Param("run") ScopedSchedulerRun run, @Param("actor") String actor);

    int setRenewLock(@Param("run") ScopedSchedulerRun run, @Param("actor") String actor);

    int setReleaseLock(@Param("run") ScopedSchedulerRun run, @Param("actor") String actor);

    int setStarted(@Param("run") ScopedSchedulerRun run, @Param("row") SchedulerHistoryDto row,
            @Param("actor") String actor);

    int setFinished(@Param("run") ScopedSchedulerRun run, @Param("row") SchedulerHistoryDto row,
            @Param("actor") String actor);

    int setAbandoned(@Param("run") ScopedSchedulerRun run, @Param("row") SchedulerHistoryDto row,
            @Param("actor") String actor);

    boolean isLeaseHeld(@Param("run") ScopedSchedulerRun run);

    SchedulerJobDto getJobInfo(@Param("scope") TenantScope scope, @Param("jobCode") String jobCode);

    SchedulerHistoryDto getInfo(@Param("scope") TenantScope scope, @Param("historyId") long historyId);
}
