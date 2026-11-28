package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotContributionMapper.Account;
import com.main.app.common.chatbot.provider.ChatbotContributionMapper.Rule;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotContributionService {
    private final ChatbotContributionMapper mapper;

    public record Contribution(List<Account> accounts, List<Rule> rules) {}

    @Transactional(readOnly = true)
    public Contribution getInfo() {
        return new Contribution(mapper.selectAccounts(), mapper.selectRules());
    }
}
