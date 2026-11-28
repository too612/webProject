package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import lombok.Data;

@Mapper
public interface ChatbotContributionMapper {
    List<Account> selectAccounts();
    List<Rule> selectRules();

    @Data
    class Account {
        private String accountLabel;
        private String bankName;
        private String accountNumber;
    }

    @Data
    class Rule {
        private String purpose;
        private String abbreviation;
    }
}
