package com.main.app.official.news.eventcalendar;

import com.main.app.official.news.eventcalendar.dto.EventCalendarDto;
import com.main.app.official.news.eventcalendar.dto.EventCalendarRequest;
import com.main.app.official.news.eventcalendar.dto.EventCategoryDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EventCalendarMapper {

    /**
     * 행사 일정 목록 조회 (구분값명 포함)
     */
    List<EventCalendarDto> selectEventList(@Param("scope") TenantScope scope);

    /**
     * 행사 구분값(com_code) 목록 조회
     */
    List<EventCategoryDto> selectCategoryList(@Param("scope") TenantScope scope);

    /**
     * 행사 일정 등록
     */
    int insertEvent(@Param("scope") TenantScope scope, @Param("request") EventCalendarRequest request,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 행사 일정 수정
     */
    int updateEvent(@Param("scope") TenantScope scope, @Param("request") EventCalendarRequest request,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 행사 일정 소프트 삭제
     */
    int softDeleteEvent(@Param("scope") TenantScope scope, @Param("eventKey") String eventKey,
            @Param("actor") String actor, @Param("ip") String ip);
}
