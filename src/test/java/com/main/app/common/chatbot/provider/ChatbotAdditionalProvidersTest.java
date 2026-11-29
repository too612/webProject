package com.main.app.common.chatbot.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.common.youtube.YouTubePlaylistService;
import com.main.app.common.youtube.YouTubePlaylistService.Video;

class ChatbotAdditionalProvidersTest {
    @Test
    void contributionUsesMapperSqlAndKeepsFormatting() throws Exception {
        var mapper = mock(ChatbotContributionMapper.class);
        var account = new ChatbotContributionMapper.Account();
        account.setAccountLabel("헌금");
        account.setBankName("은행");
        account.setAccountNumber("sample");
        var rule = new ChatbotContributionMapper.Rule();
        rule.setPurpose("감사");
        rule.setAbbreviation("감");
        when(mapper.selectAccounts()).thenReturn(List.of(account));
        when(mapper.selectRules()).thenReturn(List.of(rule));
        var provider = new ContributionProvider(new ChatbotContributionService(mapper));
        assertThat(provider.resolve("").get("contribution_info"))
                .isEqualTo("- 헌금: 은행 sample\n\n헌금 표기 방법:\n- 감사: 감");

        var configuration = new Configuration();
        for (String resource : List.of(
                "mapper/official/about/contribution/ContributionMapper.xml",
                "mapper/common/chatbot/provider/ChatbotContributionMapper.xml")) {
            try (var input = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        for (String id : List.of("selectAccounts", "selectRules")) {
            String screenSql = configuration.getMappedStatement(
                    "com.main.app.official.about.contribution.ContributionMapper." + id).getBoundSql(null).getSql();
            String chatbotSql = configuration.getMappedStatement(
                    ChatbotContributionMapper.class.getName() + "." + id).getBoundSql(null).getSql();
            assertThat(chatbotSql.replaceAll("\\s+", " ").trim())
                    .isEqualTo(screenSql.replaceAll("\\s+", " ").trim());
        }
    }

    @Test
    void liveUsesCommonPlaylistAndFallback() throws Exception {
        var playlist = mock(YouTubePlaylistService.class);
        var mapper = mock(ChatbotLiveMapper.class);
        var fallback = new ChatbotLiveMapper.Item();
        fallback.setTitle("대체 영상");
        when(playlist.getItems(null))
                .thenReturn(Optional.of(List.of(new Video("영상", "", "", "id", true))))
                .thenReturn(Optional.empty());
        when(mapper.selectFallbackItems()).thenReturn(List.of(fallback));
        var provider = new LiveProvider(new ChatbotLiveService(playlist, mapper));
        assertThat(provider.resolve("").get("live_items")).isEqualTo("- 영상");
        assertThat(provider.resolve("").get("live_items")).isEqualTo("- 대체 영상");
        verify(mapper).selectFallbackItems();

        var configuration = new Configuration();
        for (String resource : List.of(
                "mapper/official/worship/live/LiveMapper.xml",
                "mapper/common/chatbot/provider/ChatbotLiveMapper.xml")) {
            try (var input = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        String screenSql = configuration.getMappedStatement(
                "com.main.app.official.worship.live.LiveMapper.selectLiveItems").getBoundSql(null).getSql();
        String chatbotSql = configuration.getMappedStatement(
                ChatbotLiveMapper.class.getName() + ".selectFallbackItems").getBoundSql(null).getSql();
        assertThat(chatbotSql.replaceAll("\\s+", " ").trim())
                .isEqualTo(screenSql.replaceAll("\\s+", " ").trim());
    }

    @Test
    void sermonUsesCurrentScopeAndSkipsSecretRows() throws Exception {
        var scope = new TenantScope(101, 2);
        var domains = mock(TenantDomainService.class);
        var mapper = mock(ChatbotSermonMapper.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        var search = new ChatbotSermonMapper.Search(101, 2, "믿음");
        var publicSermon = new ChatbotSermonMapper.Sermon();
        publicSermon.setTitle("공개 설교");
        publicSermon.setSermonDate("2026-01-02");
        var secret = new ChatbotSermonMapper.Sermon();
        secret.setTitle("비밀 설교");
        secret.setSecret("Y");
        when(mapper.selectSermons(search)).thenReturn(List.of(publicSermon, secret));
        var provider = new SermonSearchProvider(new ChatbotSermonService(mapper, domains));

        assertThat(provider.resolve("믿음 설교").get("sermon_items"))
                .contains("공개 설교", "2026-01-02").doesNotContain("비밀 설교");
        verify(mapper).selectSermons(search);

        var configuration = new Configuration();
        String resource = "mapper/common/chatbot/provider/ChatbotSermonMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(ChatbotSermonMapper.class.getName() + ".selectSermons");
        var bound = statement.getBoundSql(search);
        assertThat(bound.getSql()).contains("tenant_id = ?", "branch_id = ?", "menu_key = 'SERMON'",
                "status = 'PUBLISHED'", "NOT is_deleted", "content_text LIKE", "metadata ->> 'sermonDate'",
                "metadata ->> 'preacher'", "metadata ->> 'scripture'", "DESC LIMIT 5")
                .doesNotContain("믿음");
        assertThat(bound.getParameterMappings()).extracting(mapping -> mapping.getProperty())
                .containsExactly("tenantId", "branchId", "keyword", "keyword");
        assertThat(statement.getBoundSql(new ChatbotSermonMapper.Search(101, 2, null)).getSql())
                .doesNotContain("content_text LIKE");
    }

    @Test
    void removedBoardsFailExplicitlyAndProvidersKeepTheirFormatting() {
        var unavailable = new ChatbotLegacyBoardService();
        assertThatThrownBy(unavailable::getChildren).isInstanceOf(IllegalStateException.class).hasMessageContaining("SQL");
        assertThatThrownBy(unavailable::getYouth).isInstanceOf(IllegalStateException.class).hasMessageContaining("SQL");
        assertThatThrownBy(unavailable::getFamilyNews).isInstanceOf(IllegalStateException.class).hasMessageContaining("SQL");

        var service = mock(ChatbotLegacyBoardService.class);
        var item = new ChatbotLegacyBoardService.Item();
        item.setTitle("소식");
        item.setInsDt(LocalDateTime.of(2026, 1, 2, 0, 0));
        var secret = new ChatbotLegacyBoardService.Item();
        secret.setSecret("Y");
        secret.setTitle("비공개");
        when(service.getChildren()).thenReturn(List.of(item, secret));
        when(service.getYouth()).thenReturn(List.of(item, secret));
        when(service.getFamilyNews()).thenReturn(List.of(item, secret));
        assertThat(new ChildrenProvider(service).resolve("").get("children_items")).isEqualTo("- 소식 (2026-01-02)");
        assertThat(new YouthProvider(service).resolve("").get("youth_items")).isEqualTo("- 소식 (2026-01-02)");
        assertThat(new FamilyNewsProvider(service).resolve("").get("family_items")).isEqualTo("- 소식 (2026-01-02)");
    }
}
