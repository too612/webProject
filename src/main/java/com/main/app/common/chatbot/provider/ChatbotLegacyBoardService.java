package com.main.app.common.chatbot.provider;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.Data;

@Service
public class ChatbotLegacyBoardService {
    @Data
    public static class Item {
        private String title;
        private String secret;
        private LocalDateTime insDt;
    }

    public List<Item> getChildren() {
        throw new IllegalStateException("주일학교 게시판 조회 SQL이 제거되어 챗봇 조회를 사용할 수 없습니다.");
    }

    public List<Item> getYouth() {
        throw new IllegalStateException("중고등부·청년부 게시판 조회 SQL이 제거되어 챗봇 조회를 사용할 수 없습니다.");
    }

    public List<Item> getFamilyNews() {
        throw new IllegalStateException("경조사 게시판 조회 SQL이 제거되어 챗봇 조회를 사용할 수 없습니다.");
    }
}
