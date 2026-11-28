package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotHistoryMapper {
    List<HistoryRow> selectHistory(TenantScope scope);

    @Data
    class HistoryRow {
        private Long historyId;
        private Long eventId;
        private String year;
        private String date;
        private String description;
    }
}
