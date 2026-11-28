package com.main.app.common.chatbot.provider;

import com.main.app.common.chatbot.ChatbotDataProvider;
import com.main.app.common.chatbot.provider.ChatbotContributionMapper.Account;
import com.main.app.common.chatbot.provider.ChatbotContributionMapper.Rule;
import com.main.app.common.chatbot.provider.ChatbotContributionService.Contribution;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ContributionProvider implements ChatbotDataProvider {

    private final ChatbotContributionService contributionService;

    @Override
    public String intentCode() {
        return "CONTRIBUTION";
    }

    @Override
    public Map<String, String> resolve(String message) {
        Contribution contribution = contributionService.getInfo();
        Map<String, String> slots = new LinkedHashMap<>();
        if (contribution == null) {
            slots.put("contribution_info", "온라인헌금 정보를 확인할 수 없습니다.");
            return slots;
        }

        StringBuilder result = new StringBuilder();
        if (contribution.accounts() != null) {
            for (Account account : contribution.accounts()) {
                result.append("- ").append(account.getAccountLabel()).append(": ")
                        .append(account.getBankName()).append(" ")
                        .append(account.getAccountNumber()).append("\n");
            }
        }
        if (contribution.rules() != null && !contribution.rules().isEmpty()) {
            result.append("\n헌금 표기 방법:\n");
            for (Rule rule : contribution.rules()) {
                result.append("- ").append(rule.getPurpose()).append(": ")
                        .append(rule.getAbbreviation()).append("\n");
            }
        }
        slots.put("contribution_info", result.toString().trim());
        return slots;
    }
}