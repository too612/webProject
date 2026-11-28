package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import lombok.Data;

@Mapper
public interface ChatbotSermonMapper {
    List<Sermon> selectSermons(Search search);

    record Search(long tenantId, long branchId, String keyword) {}

    @Data
    class Sermon {
        private Long postId;
        private String title;
        private String sermonDate;
        private String scriptureReference;
        private String preacherName;
        private String secret;
    }
}
