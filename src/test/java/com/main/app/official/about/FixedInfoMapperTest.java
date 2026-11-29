package com.main.app.official.about;

import java.io.InputStream;
import java.sql.PreparedStatement;
import java.util.List;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import com.main.app.official.about.contribution.ContributionMapper;
import com.main.app.official.about.contribution.ContributionService;
import com.main.app.official.about.contribution.dto.ContributionDto;
import com.main.app.official.about.contribution.dto.ContributionDto.Account;
import com.main.app.official.about.contribution.dto.ContributionDto.Rule;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FixedInfoMapperTest {
    @Test
    void nestedContributionTypesKeepResponseJsonContract() {
        var mapper = mock(ContributionMapper.class);
        var info = new ContributionDto();
        info.setTitle("Title");
        info.setSubtitle("Subtitle");
        info.setNamingGuide("Guide");
        info.setNamingExample("Example");
        var account = new Account();
        account.setAccountType("general");
        account.setAccountLabel("Label");
        account.setBankName("Bank");
        account.setAccountNumber("Number");
        account.setAccountHolder("Holder");
        var rule = new Rule();
        rule.setPurpose("Purpose");
        rule.setAbbreviation("P");
        when(mapper.selectInfo()).thenReturn(info);
        when(mapper.selectAccounts()).thenReturn(List.of(account));
        when(mapper.selectRules()).thenReturn(List.of(rule));

        var json = new ObjectMapper();
        JsonNode response = json.valueToTree(new ContributionService(mapper).getInfo());
        assertThat(response).isEqualTo(json.readTree("""
                {"title":"Title","subtitle":"Subtitle","namingGuide":"Guide","namingExample":"Example",
                 "accounts":[{"accountType":"general","accountLabel":"Label","bankName":"Bank",
                              "accountNumber":"Number","accountHolder":"Holder"}],
                 "rules":[{"purpose":"Purpose","abbreviation":"P"}]}
                """));
    }

    @Test
    void parsesFixedInfoStatementsAndKeepsContributionMapperSqlAligned() throws Exception {
        var configuration = new Configuration();
        for (String resource : List.of(
                "mapper/official/about/location/LocationMapper.xml",
                "mapper/official/about/contribution/ContributionMapper.xml",
                "mapper/common/chatbot/provider/ChatbotContributionMapper.xml")) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        String location = "com.main.app.official.about.location.LocationMapper.";
        String contribution = "com.main.app.official.about.contribution.ContributionMapper.";
        String chatbot = "com.main.app.common.chatbot.provider.ChatbotContributionMapper.";
        for (String id : List.of(location + "selectLocationInfo", contribution + "selectInfo",
                contribution + "selectAccounts", contribution + "selectRules",
                chatbot + "selectAccounts", chatbot + "selectRules")) {
            var mapped = configuration.getMappedStatement(id);
            var sql = mapped.getBoundSql(null);
            assertThat(sql.getParameterMappings()).isEmpty();
            configuration.newParameterHandler(mapped, null, sql).setParameters(mock(PreparedStatement.class));
        }
        for (String id : List.of("selectAccounts", "selectRules")) {
            String screenSql = configuration.getMappedStatement(contribution + id)
                    .getBoundSql(null).getSql().replaceAll("\\s+", " ").trim();
            String chatbotSql = configuration.getMappedStatement(chatbot + id)
                    .getBoundSql(null).getSql().replaceAll("\\s+", " ").trim();
            assertThat(chatbotSql).isEqualTo(screenSql);
        }
    }
}
