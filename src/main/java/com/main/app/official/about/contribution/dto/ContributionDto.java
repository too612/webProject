package com.main.app.official.about.contribution.dto;

import lombok.Data;

import java.util.List;

@Data
public class ContributionDto {

    private String title;
    private String subtitle;
    private String namingGuide;
    private String namingExample;
    private List<Account> accounts;
    private List<Rule> rules;

    @Data
    public static class Account {
        private String accountType;
        private String accountLabel;
        private String bankName;
        private String accountNumber;
        private String accountHolder;
    }

    @Data
    public static class Rule {
        private String purpose;
        private String abbreviation;
    }
}
