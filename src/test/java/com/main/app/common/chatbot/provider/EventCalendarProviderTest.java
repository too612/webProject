package com.main.app.common.chatbot.provider;

import com.main.app.official.news.eventcalendar.EventCalendarService;
import com.main.app.official.news.eventcalendar.EventCalendarController;
import com.main.app.official.news.eventcalendar.EventCalendarMapper;
import com.main.app.official.news.eventcalendar.dto.EventCalendarDto;
import com.main.app.official.news.eventcalendar.dto.EventCalendarRequest;
import com.main.app.official.news.eventcalendar.dto.EventCategoryDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EventCalendarProviderTest {

    @Test
    void calendarServicePassesTheResolvedScopeAndVerifiedActor() {
        var mapper = mock(EventCalendarMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        var service = new EventCalendarService(mapper, domains);
        var request = new EventCalendarRequest();
        request.setCategoryCd("201-010");
        request.setTitle("Event");
        request.setStartDtm(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        request.setEndDtm(OffsetDateTime.parse("2026-01-01T11:00:00Z"));
        request.setUpdatedBy("untrusted");
        request.setUpdatedIp("203.0.113.1");
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(mapper.insertEvent(scope, request, "operator", "192.0.2.1")).thenReturn(1);
        when(mapper.updateEvent(scope, request, "operator", "192.0.2.1")).thenReturn(1);
        when(mapper.softDeleteEvent(scope, "key", "operator", "192.0.2.1")).thenReturn(1);

        service.getList();
        service.getCategoryList();
        service.setCreate(request, "operator", "192.0.2.1");
        service.setUpdate("key", request, "operator", "192.0.2.1");
        service.delRemove("key", "operator", "192.0.2.1");

        verify(mapper).selectEventList(scope);
        verify(mapper).selectCategoryList(scope);
        verify(mapper).insertEvent(scope, request, "operator", "192.0.2.1");
        verify(mapper).updateEvent(scope, request, "operator", "192.0.2.1");
        verify(mapper).softDeleteEvent(scope, "key", "operator", "192.0.2.1");
    }

    @Test
    void calendarWriteRequiresPrincipalAndUsesTheCurrentRequestIp() {
        var service = mock(EventCalendarService.class);
        var controller = new EventCalendarController(service);
        var request = new EventCalendarRequest();
        var http = new MockHttpServletRequest();
        assertThatThrownBy(() -> controller.setCreate(request, http))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(service);
        http.setUserPrincipal(() -> "operator");
        http.setRemoteAddr("192.0.2.1");
        controller.setCreate(request, http);
        verify(service).setCreate(request, "operator", "192.0.2.1");
    }

    @Test
    void calendarSqlScopesCategoriesReadsAndWritesAndRecordsAudit() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("event-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/official/news/eventcalendar/EventCalendarMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String chatbotResource = "mapper/common/chatbot/provider/ChatbotEventCalendarMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(chatbotResource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, chatbotResource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("CREATE EXTENSION IF NOT EXISTS pgcrypto");
                    statement.execute(Files.readString(Path.of("docs", "table", "cal_event.sql")));
                    statement.execute("""
                            CREATE TEMP TABLE com_code (
                                tenant_id bigint, branch_id bigint, code varchar(7), code_name varchar(100),
                                parent_code varchar(7), extra1 varchar(200), use_yn char(1),
                                is_deleted boolean, sort_order integer
                            );
                            INSERT INTO com_code VALUES
                                (101,1,'201-010','Category A','201','sky','Y',false,1),
                                (101,2,'201-010','Category B','201','green','Y',false,1),
                                (102,1,'201-010','Category C','201','red','Y',false,1),
                                (101,1,'201-020','Deleted','201',NULL,'Y',true,2);
                            INSERT INTO cal_event
                                (tenant_id,branch_id,event_key,category_cd,title,start_dtm,end_dtm,created_by)
                            VALUES (101,1,repeat('a',80),'201-010','Event A',now(),now(),'fixture'),
                                   (101,2,repeat('a',80),'201-010','Event B',now(),now(),'fixture'),
                                   (102,1,repeat('a',80),'201-010','Event C',now(),now(),'fixture')
                            """);
                    var mapper = session.getMapper(EventCalendarMapper.class);
                    var chatbotMapper = session.getMapper(ChatbotEventCalendarMapper.class);
                    var a = new TenantScope(101, 1);
                    var b = new TenantScope(101, 2);
                    var c = new TenantScope(102, 1);
                    assertThat(mapper.selectEventList(a)).extracting(EventCalendarDto::getCategoryName)
                            .containsExactly("Category A");
                    assertThat(mapper.selectEventList(b)).extracting(EventCalendarDto::getCategoryName)
                            .containsExactly("Category B");
                    assertThat(mapper.selectEventList(c)).extracting(EventCalendarDto::getCategoryName)
                            .containsExactly("Category C");
                    assertThat(chatbotMapper.selectEvents(a))
                            .extracting(ChatbotEventCalendarMapper.Event::getCategoryName).containsExactly("Category A");
                    assertThat(chatbotMapper.selectEvents(b))
                            .extracting(ChatbotEventCalendarMapper.Event::getCategoryName).containsExactly("Category B");
                    assertThat(chatbotMapper.selectEvents(c))
                            .extracting(ChatbotEventCalendarMapper.Event::getCategoryName).containsExactly("Category C");
                    assertThat(mapper.selectCategoryList(a)).extracting(EventCategoryDto::getCodeName)
                            .containsExactly("Category A");
                    var request = new EventCalendarRequest();
                    request.setCategoryCd("201-010");
                    request.setTitle("Updated A");
                    request.setStartDtm(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
                    request.setEndDtm(OffsetDateTime.parse("2026-01-01T11:00:00Z"));
                    request.setAllDayYn("N");
                    request.setColorCd("sky");
                    statement.execute("""
                            INSERT INTO cal_event
                                (tenant_id,branch_id,event_key,category_cd,title,start_dtm,end_dtm,created_by)
                            VALUES (101,2,repeat('b',80),'201-010','Branch B only',now(),now(),'fixture')
                            """);
                    request.setEventKey("b".repeat(80));
                    assertThat(mapper.updateEvent(a, request, "operator", "192.0.2.1")).isZero();
                    assertThat(mapper.softDeleteEvent(a, "b".repeat(80), "operator", "192.0.2.1")).isZero();
                    request.setEventKey("a".repeat(80));
                    assertThat(mapper.updateEvent(a, request, "operator", "192.0.2.1")).isEqualTo(1);
                    assertThat(mapper.selectEventList(b)).extracting(EventCalendarDto::getTitle)
                            .containsExactlyInAnyOrder("Event B", "Branch B only");
                    assertThat(mapper.insertEvent(a, request, "operator", "192.0.2.1")).isEqualTo(1);
                    assertThat(mapper.softDeleteEvent(a, "a".repeat(80), "operator", "192.0.2.1")).isEqualTo(1);
                    assertThat(mapper.softDeleteEvent(a, "a".repeat(80), "operator", "192.0.2.1")).isZero();
                    assertThat(mapper.selectEventList(a)).extracting(EventCalendarDto::getTitle)
                            .containsExactly("Updated A");
                    assertThat(mapper.selectEventList(c)).extracting(EventCalendarDto::getTitle)
                            .containsExactly("Event C");
                    try (var rows = statement.executeQuery("""
                            SELECT is_deleted, use_yn, deleted_by, updated_ip::text
                            FROM cal_event WHERE tenant_id=101 AND branch_id=1 AND event_key=repeat('a',80)
                            """)) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getBoolean(1)).isTrue();
                        assertThat(rows.getString(2)).isEqualTo("N");
                        assertThat(rows.getString(3)).isEqualTo("operator");
                        assertThat(rows.getString(4)).isEqualTo("192.0.2.1/32");
                    }
                    try (var rows = statement.executeQuery("""
                            SELECT created_by, created_ip::text FROM cal_event
                            WHERE tenant_id=101 AND branch_id=1 AND NOT is_deleted
                            """)) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(1)).isEqualTo("operator");
                        assertThat(rows.getString(2)).isEqualTo("192.0.2.1/32");
                    }
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void filtersEventsByMonth() {
        ChatbotEventCalendarService service = mock(ChatbotEventCalendarService.class);
        when(service.getList()).thenReturn(List.of(
                event("8월 행사", "2026-08-10T10:00:00+09:00"),
                event("9월 행사", "2026-09-10T10:00:00+09:00")));

        String reply = new EventCalendarProvider(service).resolve("8월 행사 알려줘").get("event_items");

        assertTrue(reply.contains("8월 행사"));
        assertTrue(!reply.contains("9월 행사"));
    }

    @Test
    void filtersEventsForSundaySchool() {
        ChatbotEventCalendarService service = mock(ChatbotEventCalendarService.class);
        ChatbotEventCalendarMapper.Event schoolEvent = event("주일학교 여름행사", "2026-08-10T10:00:00+09:00");
        schoolEvent.setDescription("주일학교 행사");
        when(service.getList()).thenReturn(List.of(
                schoolEvent,
                event("청년부 행사", "2026-08-11T10:00:00+09:00")));

        String reply = new EventCalendarProvider(service).resolve("주일학교 행사 알려줘").get("event_items");

        assertTrue(reply.contains("주일학교 여름행사"));
        assertTrue(!reply.contains("청년부 행사"));
    }

    private ChatbotEventCalendarMapper.Event event(String title, String start) {
        var event = new ChatbotEventCalendarMapper.Event();
        event.setTitle(title);
        event.setStartDtm(OffsetDateTime.parse(start));
        return event;
    }
}