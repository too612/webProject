package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.youtube.YouTubePlaylistService;
import com.main.app.common.youtube.YouTubePlaylistService.Video;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotLiveService {
    private final YouTubePlaylistService playlistService;
    private final ChatbotLiveMapper mapper;

    @Transactional(readOnly = true)
    public List<String> getTitles() {
        return playlistService.getItems(null)
                .map(items -> items.stream().map(Video::title).toList())
                .orElseGet(() -> mapper.selectFallbackItems().stream()
                        .map(ChatbotLiveMapper.Item::getTitle).toList());
    }
}
