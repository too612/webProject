package com.main.app.official.about.history;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryEventDto;
import com.main.app.official.about.history.dto.HistoryYearDto;

@Mapper
public interface ScopedHistoryMapper {
    List<HistoryYearDto> selectYears(@Param("scope") TenantScope scope);

    List<HistoryEventDto> selectEvents(@Param("scope") TenantScope scope);

    List<HistoryYearDto> selectStoredYears(@Param("scope") TenantScope scope);

    List<HistoryEventDto> selectStoredEvents(@Param("scope") TenantScope scope);

    Long lockScope(@Param("scope") TenantScope scope);

    /** Hold this row lock for the transaction before changing its events or deleting the year. */
    Long lockYear(@Param("scope") TenantScope scope, @Param("historyId") long historyId);

    int insertYear(@Param("scope") TenantScope scope, @Param("year") HistoryYearDto year,
            @Param("actor") String actor, @Param("ip") String ip);

    int updateYear(@Param("scope") TenantScope scope, @Param("year") HistoryYearDto year,
            @Param("actor") String actor, @Param("ip") String ip);

    int insertEvent(@Param("scope") TenantScope scope, @Param("event") HistoryEventDto event,
            @Param("actor") String actor, @Param("ip") String ip);

    int updateEvent(@Param("scope") TenantScope scope, @Param("event") HistoryEventDto event,
            @Param("actor") String actor, @Param("ip") String ip);

    int deleteEvent(@Param("scope") TenantScope scope, @Param("eventId") long eventId,
            @Param("actor") String actor, @Param("ip") String ip);

    int deleteEventsForYear(@Param("scope") TenantScope scope, @Param("historyId") long historyId,
            @Param("actor") String actor, @Param("ip") String ip);

    int deleteYear(@Param("scope") TenantScope scope, @Param("historyId") long historyId,
            @Param("actor") String actor, @Param("ip") String ip);
}
