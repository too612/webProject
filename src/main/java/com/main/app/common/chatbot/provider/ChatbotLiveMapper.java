package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import lombok.Data;

@Mapper
public interface ChatbotLiveMapper {
    List<Item> selectFallbackItems();

    @Data
    class Item {
        private String title;
    }
}
