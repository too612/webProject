package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotIndexMapper {
    List<Item> selectNotices(TenantScope scope);
    List<Item> selectBulletins(TenantScope scope);
    List<Item> selectGalleries(TenantScope scope);

    @Data
    class Item {
        private String id;
        private String title;
        private String date;
    }
}
