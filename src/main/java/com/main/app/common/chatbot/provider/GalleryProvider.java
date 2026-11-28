package com.main.app.common.chatbot.provider;

import com.main.app.common.chatbot.ChatbotDataProvider;
import com.main.app.common.chatbot.provider.ChatbotIndexMapper.Item;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GalleryProvider implements ChatbotDataProvider {

    private final ChatbotIndexService chatbotIndexService;

    @Override
    public String intentCode() {
        return "GALLERY";
    }

    @Override
    public Map<String, String> resolve(String message) {
        Map<String, String> slots = new LinkedHashMap<>();
        List<Item> items = chatbotIndexService.getGalleries();
        if (items == null || items.isEmpty()) {
            slots.put("gallery_items", "아직 등록된 앨범이 없습니다.");
            return slots;
        }
        StringBuilder sb = new StringBuilder();
        for (Item item : items) {
            sb.append("- ").append(item.getDate() == null ? "" : item.getDate())
                    .append(" ").append(item.getTitle()).append("\n");
        }
        slots.put("gallery_items", sb.toString().trim());
        return slots;
    }
}
