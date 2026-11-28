package com.main.app.official.worship.live;

import com.main.app.official.worship.live.dto.LiveDto;
import com.main.app.official.worship.live.dto.LiveStreamStatusDto;
import com.main.app.common.youtube.YouTubePlaylistService;
import com.main.app.common.youtube.YouTubePlaylistService.Video;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class LiveService {

    private static final String YOUTUBE_LIVE_SEARCH_URL =
            "https://www.googleapis.com/youtube/v3/search?part=snippet&channelId=%s&eventType=live&type=video&maxResults=1&key=%s";

    private final LiveMapper liveMapper;
    private final YouTubePlaylistService playlistService;
    private final RestTemplate restTemplate = new RestTemplate(); // 빈 등록 대신 필드 인스턴스화 (Warning 방지)

    @Value("${youtube.api-key:}")
    private String youtubeApiKey;

    @Value("${youtube.channel-id:}")
    private String youtubeChannelId;

    @Transactional(readOnly = true)
    public List<LiveDto> getLiveItems(String category) {
        return playlistService.getItems(category)
                .map(items -> items.stream().map(LiveService::toLiveDto).toList())
                .orElseGet(liveMapper::selectLiveItems);
    }

    /**
     * 현재 실시간 라이브 방송 상태를 조회한다.
     * <p>
     * YouTube Data API {@code search?eventType=live&channelId=...} 로 현재 진행 중인
     * 라이브 영상 ID를 해석한다. 방송 중이 아니면 {@code live=false} 이고,
     * API 호출 자체가 실패(키/네트워크 문제)하면 {@code available=false} 를 반환해
     * 프론트엔드가 기존 {@code live_stream?channel=} embed 방식으로 폴백하게 한다.
     */
    @SuppressWarnings("unchecked")
    public LiveStreamStatusDto getLiveStreamStatus() {
        LiveStreamStatusDto status = new LiveStreamStatusDto();
        status.setLive(false);
        status.setAvailable(false);
        status.setChannelUrl("https://www.youtube.com/channel/" + youtubeChannelId);

        // API 키 또는 채널 ID가 설정되지 않았으면 라이브 여부를 확인할 수 없다.
        if (youtubeApiKey.isBlank() || youtubeChannelId.isBlank()) {
            log.info("[YouTube API] 라이브 조회 설정 부족 - apiKey={}, channelId={}",
                    youtubeApiKey.isBlank() ? "미설정" : "설정됨",
                    youtubeChannelId.isBlank() ? "미설정" : "설정됨");
            return status;
        }

        try {
            String url = String.format(YOUTUBE_LIVE_SEARCH_URL, youtubeChannelId, youtubeApiKey);
            log.info("[YouTube API] 라이브 방송 상태 조회 요청");

            HttpHeaders headers = new HttpHeaders();
            headers.set("Referer", "http://localhost:5173/");
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ParameterizedTypeReference<Map<String, Object>> typeReference =
                    new ParameterizedTypeReference<>() {
                    };
            ResponseEntity<Map<String, Object>> responseEntity =
                    restTemplate.exchange(url, HttpMethod.GET, entity, typeReference);
            Map<String, Object> response = responseEntity.getBody();

            // 응답을 정상 수신했으므로 라이브 여부를 확인했다.
            status.setAvailable(true);

            if (response != null && response.get("items") != null) {
                List<Map<String, Object>> items = (List<Map<String, Object>>) response.get("items");
                if (!items.isEmpty()) {
                    Map<String, Object> item = items.get(0);
                    Map<String, Object> id = (Map<String, Object>) item.get("id");
                    Map<String, Object> snippet = (Map<String, Object>) item.get("snippet");

                    status.setLive(true);
                    if (id != null) {
                        status.setVideoId((String) id.get("videoId"));
                    }
                    if (snippet != null) {
                        status.setTitle((String) snippet.get("title"));
                    }
                }
            }
            log.info("[YouTube API] 라이브 방송 상태 조회 완료 - live={}, videoId={}",
                    status.isLive(), status.getVideoId());
        } catch (Exception e) {
            status.setAvailable(false);
            log.warn("[YouTube API] 라이브 방송 상태 조회 실패 - 유형: {}", e.getClass().getSimpleName());
        }
        return status;
    }

    private static LiveDto toLiveDto(Video video) {
        LiveDto dto = new LiveDto();
        dto.setTabType("videos");
        dto.setTitle(video.title());
        dto.setDescription(video.description());
        dto.setThumbnailUrl(video.thumbnailUrl());
        if (video.videoIdPresent()) {
            dto.setVideoId(video.videoId());
            dto.setLinkUrl("https://www.youtube.com/watch?v=" + dto.getVideoId());
        }
        dto.setCta("영상 시청");
        return dto;
    }
}
