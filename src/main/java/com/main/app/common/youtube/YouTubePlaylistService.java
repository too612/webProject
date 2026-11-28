package com.main.app.common.youtube;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class YouTubePlaylistService {
    private static final String ITEMS_URL =
            "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&maxResults=50&playlistId=%s&key=%s";
    private static final String[] THUMBNAIL_PRIORITY = {"high", "standard", "default"};
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${youtube.api-key:}")
    private String youtubeApiKey;

    public record Video(String title, String description, String thumbnailUrl, String videoId,
            boolean videoIdPresent) {}

    /**
     * 재생목록을 조회한다. 설정이 없거나 연동이 실패하면 호출자가 대체 데이터를 조회한다.
     */
    @SuppressWarnings("unchecked")
    public Optional<List<Video>> getItems(String category) {
        if (youtubeApiKey.isBlank()) {
            return Optional.empty();
        }
        try {
            String url = String.format(ITEMS_URL, resolvePlaylistId(category), youtubeApiKey);
            log.info("[YouTube API] 재생목록 조회 요청");
            HttpHeaders headers = new HttpHeaders();
            headers.set("Referer", "http://localhost:5173/");
            var response = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            Map<String, Object> body = response.getBody();
            log.info("[YouTube API] 응답 상태 코드: {}", response.getStatusCode());
            if (body == null || body.get("items") == null) {
                log.warn("[YouTube API] 응답에 'items' 데이터가 포함되어 있지 않습니다.");
                return Optional.of(new ArrayList<>());
            }
            List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
            log.info("[YouTube API] 파싱된 아이템 개수: {}", items.size());
            return Optional.of(items.stream().filter(YouTubePlaylistService::isPublicVideo)
                    .map(YouTubePlaylistService::toVideo).limit(10).toList());
        } catch (Exception exception) {
            log.error("[YouTube API] 연동 중 예외 발생 - 유형: {}", exception.getClass().getSimpleName());
            log.info("[YouTube API] API 실패로 인해 DB(XML) 폴백 데이터를 반환합니다.");
            return Optional.empty();
        }
    }

    private static String resolvePlaylistId(String category) {
        if ("sunday_evening".equals(category)) {
            return "PLC_CvPDsdtIU3meLfrT21TKpptIIF4ijp";
        }
        if ("wednesday".equals(category)) {
            return "PLC_CvPDsdtIUDVdT443IlBkvkmXvLAUXc";
        }
        if ("friday".equals(category)) {
            return "PLC_CvPDsdtIV8zeL2tKYdJv0TPpWzM6Rw";
        }
        return "PLC_CvPDsdtIVIxa3lbU-nnTClQk4fJnF2";
    }

    @SuppressWarnings("unchecked")
    private static boolean isPublicVideo(Map<String, Object> item) {
        Map<String, Object> snippet = (Map<String, Object>) item.get("snippet");
        if (snippet == null) {
            return false;
        }
        String title = (String) snippet.get("title");
        return title != null && !"Private video".equalsIgnoreCase(title)
                && !"Deleted video".equalsIgnoreCase(title)
                && !"This video is private.".equalsIgnoreCase(title);
    }

    @SuppressWarnings("unchecked")
    private static Video toVideo(Map<String, Object> item) {
        Map<String, Object> snippet = (Map<String, Object>) item.get("snippet");
        Map<String, Object> thumbnails = snippet != null ? (Map<String, Object>) snippet.get("thumbnails") : null;
        Map<String, Object> resourceId = snippet != null ? (Map<String, Object>) snippet.get("resourceId") : null;
        String videoId = resourceId != null && resourceId.containsKey("videoId")
                ? (String) resourceId.get("videoId") : null;
        return new Video(
                snippet != null ? String.valueOf(snippet.getOrDefault("title", "제목 없음")) : "제목 없음",
                snippet != null ? String.valueOf(snippet.getOrDefault("description", "")) : "",
                extractThumbnailUrl(thumbnails), videoId, resourceId != null && resourceId.containsKey("videoId"));
    }

    private static String extractThumbnailUrl(Map<String, Object> thumbnails) {
        if (thumbnails != null) {
            for (String key : THUMBNAIL_PRIORITY) {
                Object thumbnail = thumbnails.get(key);
                String url = thumbnail instanceof Map<?, ?> values ? (String) values.get("url") : null;
                if (url != null) {
                    return url;
                }
            }
        }
        return "";
    }
}
