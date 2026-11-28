package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotWorshipTimeMapper {
    List<Item> selectItems(TenantScope scope);

    @Data
    class Item {
        private Long timeId;
        private String category;
        private String title;
        private String time;
        private String location;
    }
}
