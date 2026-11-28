package com.main.app.common.chatbot.provider;

import com.main.app.common.chatbot.ChatbotDataProvider;
import com.main.app.common.chatbot.provider.ChatbotLegacyBoardService.Item;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class FamilyNewsProvider implements ChatbotDataProvider {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ChatbotLegacyBoardService boardService;

    @Override
    public String intentCode() {
        return "FAMILY_NEWS";
    }

    @Override
    public Map<String, String> resolve(String message) {
        List<Item> items = boardService.getFamilyNews();
        StringBuilder result = new StringBuilder();
        if (items != null) {
            for (Item item : items) {
                if (item == null || "Y".equalsIgnoreCase(item.getSecret())) {
                    continue;
                }
                result.append("- ").append(item.getTitle());
                if (item.getInsDt() != null) {
                    result.append(" (").append(item.getInsDt().format(DATE_FORMAT)).append(")");
                }
                result.append("\n");
            }
        }
        Map<String, String> slots = new LinkedHashMap<>();
        slots.put("family_items", result.length() == 0
                ? "등록된 경조사 소식이 없습니다."
                : result.toString().trim());
        return slots;
    }
}