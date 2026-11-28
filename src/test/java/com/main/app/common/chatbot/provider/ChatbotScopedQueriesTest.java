package com.main.app.common.chatbot.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

class ChatbotScopedQueriesTest {
    @Test
    void servicesPassTheResolvedScopeToTheirOwnMappers() {
        var scope = new TenantScope(101, 2);
        var domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        var index = mock(ChatbotIndexMapper.class);
        var events = mock(ChatbotEventCalendarMapper.class);
        var times = mock(ChatbotWorshipTimeMapper.class);
        var groups = mock(ChatbotGroupMapper.class);

        var indexService = new ChatbotIndexService(index, domains);
        indexService.getNotices();
        indexService.getBulletins();
        indexService.getGalleries();
        new ChatbotEventCalendarService(events, domains).getList();
        new ChatbotWorshipTimeService(times, domains).getTimeItems();
        var groupService = new ChatbotGroupService(groups, domains);
        groupService.getCellGroups();
        groupService.getServiceGroups();

        verify(index).selectNotices(scope);
        verify(index).selectBulletins(scope);
        verify(index).selectGalleries(scope);
        verify(events).selectEvents(scope);
        verify(times).selectItems(scope);
        verify(groups).selectCellGroups(scope);
        verify(groups).selectServiceGroups(scope);
    }

    @Test
    void groupProvidersKeepSummaryAndLimitTheirAnswers() {
        var service = mock(ChatbotGroupService.class);
        var group = new ChatbotGroupMapper.Group();
        group.setTitle("부서");
        group.setDescription("소개");
        group.setLeaderName("담당자");
        group.setMeetingInfo("모임");
        when(service.getCellGroups()).thenReturn(java.util.Collections.nCopies(9, group));
        when(service.getServiceGroups()).thenReturn(List.of(group));
        String cells = new CellGroupProvider(service).resolve("").get("group_items");
        assertThat(cells).startsWith("셀가족 공동체가 말씀과 교제로 연결되어 함께 성장합니다.")
                .contains("- 부서 (모임): 소개");
        assertThat(cells.split("- 부서", -1)).hasSize(9);
        assertThat(new ServiceGroupProvider(service).resolve("").get("group_items"))
                .contains("- 부서: 소개 (담당: 담당자)");
    }

    @Test
    void courseProviderKeepsPlainTextAndMissingValueBehavior() throws Exception {
        var mapper = mock(ChatbotCourseMapper.class);
        var course = new ChatbotCourseMapper.Course();
        course.setTitle("양육");
        course.setContent("<p>소개</p>");
        when(mapper.selectCourse()).thenReturn(course).thenReturn(null);
        var provider = new CourseProvider(new ChatbotCourseService(mapper));
        assertThat(provider.resolve("").get("course_items")).isEqualTo("양육\n소개");
        assertThat(provider.resolve("").get("course_items")).isEqualTo("아직 등록된 양육과정 정보가 없습니다.");
        var configuration = new Configuration();
        String resource = "mapper/common/chatbot/provider/ChatbotCourseMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        assertThat(configuration.getMappedStatement(ChatbotCourseMapper.class.getName() + ".selectCourse")
                .getBoundSql(null).getSql()).contains("'Course'", "'Course content template'");
    }

    @Test
    void indexProvidersKeepTheirRespectiveAnswers() {
        var service = mock(ChatbotIndexService.class);
        var item = new ChatbotIndexMapper.Item();
        item.setTitle("제목");
        item.setDate("2026.01.02");
        when(service.getNotices()).thenReturn(List.of(item));
        when(service.getBulletins()).thenReturn(List.of(item));
        when(service.getGalleries()).thenReturn(List.of());

        assertThat(new NoticeProvider(service).resolve("").get("notice_items")).isEqualTo("- 2026.01.02 제목");
        assertThat(new BulletinProvider(service).resolve("").get("bulletin_items")).isEqualTo("- 2026.01.02 제목");
        assertThat(new GalleryProvider(service).resolve("").get("gallery_items")).isEqualTo("아직 등록된 앨범이 없습니다.");
    }

    @Test
    void historyServiceUsesRequestScopeAndProviderKeepsEmptyYearsAndFiveEventLimit() {
        var domains = mock(TenantDomainService.class);
        var mapper = mock(ChatbotHistoryMapper.class);
        var scope = new TenantScope(101, 2);
        var request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            when(domains.requireRequestScope(request)).thenReturn(scope);
            new ChatbotHistoryService(mapper, domains).getHistory();
            verify(mapper).selectHistory(scope);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        var service = mock(ChatbotHistoryService.class);
        var emptyYear = new ChatbotHistoryMapper.HistoryRow();
        emptyYear.setHistoryId(1L);
        var entries = new java.util.ArrayList<ChatbotHistoryMapper.HistoryRow>();
        entries.add(emptyYear);
        for (long i = 1; i <= 6; i++) {
            var row = new ChatbotHistoryMapper.HistoryRow();
            row.setHistoryId(2L);
            row.setEventId(i);
            row.setYear("2026");
            row.setDate("01.01");
            row.setDescription("event " + i);
            entries.add(row);
        }
        when(service.getHistory()).thenReturn(entries, List.of(emptyYear), List.of());
        var provider = new HistoryProvider(service);
        assertThat(provider.resolve("").get("history_items"))
                .contains("event 1", "event 5").doesNotContain("event 6");
        assertThat(provider.resolve("").get("history_items"))
                .isEqualTo("[최근 주요 연혁]\n\n전체 연혁은 연혁 페이지에서 확인하실 수 있습니다.");
        assertThat(provider.resolve("").get("history_items")).isEqualTo("아직 등록된 교회 연혁 정보가 없습니다.");
    }

    @Test
    void chatbotQueriesBindBothScopeValuesAndKeepPublicFilters() throws Exception {
        var configuration = new Configuration();
        var names = List.of("ChatbotIndexMapper", "ChatbotEventCalendarMapper", "ChatbotWorshipTimeMapper",
                "ChatbotHistoryMapper", "ChatbotGroupMapper");
        for (String name : names) {
            String resource = "mapper/common/chatbot/provider/" + name + ".xml";
            try (var input = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        var scope = new TenantScope(101, 2);
        for (String statement : List.of(
                "ChatbotIndexMapper.selectNotices", "ChatbotIndexMapper.selectBulletins",
                "ChatbotIndexMapper.selectGalleries", "ChatbotEventCalendarMapper.selectEvents",
                "ChatbotWorshipTimeMapper.selectItems", "ChatbotHistoryMapper.selectHistory",
                "ChatbotGroupMapper.selectCellGroups", "ChatbotGroupMapper.selectServiceGroups")) {
            var mapped = configuration.getMappedStatement("com.main.app.common.chatbot.provider." + statement);
            var boundSql = mapped.getBoundSql(scope);
            assertThat(boundSql.getParameterMappings()).extracting(mapping -> mapping.getProperty())
                    .contains("tenantId", "branchId");
            assertThat(boundSql.getSql()).contains("tenant_id = ?", "branch_id = ?", "is_deleted");
        }
        assertThat(configuration.getMappedStatement(ChatbotIndexMapper.class.getName() + ".selectNotices")
                .getBoundSql(scope).getSql()).contains("status = 'PUBLISHED'", "LIMIT 4");
        assertThat(configuration.getMappedStatement(ChatbotIndexMapper.class.getName() + ".selectBulletins")
                .getBoundSql(scope).getSql()).contains("status = 'PUBLISHED'", "LIMIT 5");
        assertThat(configuration.getMappedStatement(ChatbotIndexMapper.class.getName() + ".selectGalleries")
                .getBoundSql(scope).getSql()).contains("status = 'PUBLISHED'", "LIMIT 15");
        assertThat(configuration.getMappedStatement(ChatbotEventCalendarMapper.class.getName() + ".selectEvents")
                .getBoundSql(scope).getSql()).contains("c.tenant_id = e.tenant_id", "c.branch_id = e.branch_id",
                        "e.use_yn = 'Y'", "ORDER BY e.start_dtm, e.end_dtm");
        assertThat(configuration.getMappedStatement(ChatbotWorshipTimeMapper.class.getName() + ".selectItems")
                .getBoundSql(scope).getSql()).contains("use_yn = 'Y'", "ORDER BY order_no ASC, sort_order ASC");
        assertThat(configuration.getMappedStatement(ChatbotHistoryMapper.class.getName() + ".selectHistory")
                .getBoundSql(scope).getSql()).contains("e.tenant_id = y.tenant_id", "e.branch_id = y.branch_id",
                        "e.use_yn = 'Y'", "y.use_yn = 'Y'", "LEFT JOIN org_history_event");
        for (String id : List.of("selectCellGroups", "selectServiceGroups")) {
            assertThat(configuration.getMappedStatement(ChatbotGroupMapper.class.getName() + "." + id)
                    .getBoundSql(scope).getSql())
                    .contains("child.tenant_id = parent.tenant_id", "child.branch_id = parent.branch_id",
                            "conf_yn = 'Y'", "child.use_yn = 'Y'");
        }
    }
}
