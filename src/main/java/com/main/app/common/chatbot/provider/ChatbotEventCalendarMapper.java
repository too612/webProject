package com.main.app.common.chatbot.provider;

import java.time.OffsetDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotEventCalendarMapper {
    List<Event> selectEvents(TenantScope scope);

    @Data
    class Event {
        private String eventKey;
        private String categoryName;
        private String title;
        private String description;
        private OffsetDateTime startDtm;
        private String locationNm;
    }
}
