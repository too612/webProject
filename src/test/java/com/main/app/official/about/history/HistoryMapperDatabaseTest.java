package com.main.app.official.about.history;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.main.app.common.context.RequestContext;
import com.main.app.common.tenant.TenantScope;
import com.main.app.common.chatbot.provider.ChatbotHistoryMapper;
import com.main.app.official.about.history.dto.HistoryDto.DeleteEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.DeleteYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveYearCommand;
import com.main.app.official.about.history.dto.HistoryEventDto;
import com.main.app.official.about.history.dto.HistoryYearDto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HistoryMapperDatabaseTest {
    private static RequestContext context(TenantScope scope, String actor, String ip) {
        return new RequestContext(scope, actor, ip, null);
    }

    private static SaveYearCommand saveYearCommand(RequestContext context, HistoryYearDto year) {
        return new SaveYearCommand(
                context, year.getHistoryId(), year.getYearLabel(), year.getYearNo(), year.getSortOrder());
    }

    private static SaveEventCommand saveEventCommand(RequestContext context, HistoryEventDto event) {
        return new SaveEventCommand(context, event.getEventId(), event.getHistoryId(), event.getEventDate(),
                event.getDescription(), event.getImages(), event.getSortOrder());
    }

    @Test
    void mapperXmlStatementsMatchTheHistoryMapperContract() throws Exception {
        var configuration = mapperConfiguration();
        String namespace = HistoryMapper.class.getName();
        for (String statement : new String[] {
                "lockScope", "selectYears", "selectEvents", "selectStoredYears", "selectStoredEvents",
                "insertYear", "updateYear", "insertEvent", "updateEvent", "deleteEvent",
                "deleteEventsForYear", "deleteYear"
        }) {
            assertThat(configuration.hasStatement(namespace + "." + statement))
                    .as("HistoryMapper XML statement %s", statement)
                    .isTrue();
        }
    }

    @Test
    void mapperProxyBindsTypedCommandsAsFlatParameters() throws Exception {
        var configuration = mapperConfiguration();
        var scope = new TenantScope(101, 2);
        var context = context(scope, "operator", "192.0.2.1");
        var session = mock(SqlSession.class);
        when(session.getConfiguration()).thenReturn(configuration);
        var mapper = configuration.getMapper(HistoryMapper.class, session);

        var yearCommand = new SaveYearCommand(context, 42L, "2020", 2020, 1);
        var eventCommand = new SaveEventCommand(context, 99L, 42L, "01.01", "Opening", "[]", 1);

        mapper.selectYears(scope);
        mapper.selectEvents(scope);
        mapper.selectStoredYears(scope);
        mapper.selectStoredEvents(scope);
        mapper.lockScope(scope);
        mapper.insertYear(yearCommand);
        mapper.updateYear(yearCommand);
        mapper.insertEvent(eventCommand);
        mapper.updateEvent(eventCommand);
        mapper.deleteEvent(new DeleteEventCommand(context, 99L));
        mapper.deleteEventsForYear(new DeleteYearCommand(context, 42L));
        mapper.deleteYear(new DeleteYearCommand(context, 42L));

        assertBindings(configuration, "selectYears", scope, List.of(101L, 2L));
        assertBindings(configuration, "selectEvents", scope, List.of(101L, 2L));
        assertBindings(configuration, "selectStoredYears", scope, List.of(101L, 2L));
        assertBindings(configuration, "selectStoredEvents", scope, List.of(101L, 2L));
        assertBindings(configuration, "lockScope", scope, List.of(101L, 2L));
        assertBindings(configuration, "insertYear", yearCommand,
                List.of(101L, 2L, "2020", 2020, 1, "operator", "192.0.2.1"));
        assertBindings(configuration, "updateYear", yearCommand,
                List.of("2020", 2020, 1, "operator", "192.0.2.1", 101L, 2L, 42L));
        assertBindings(configuration, "insertEvent", eventCommand, List.of(
                101L, 2L, "01.01", "Opening", "[]", 1, "operator", "192.0.2.1", 101L, 2L, 42L));
        assertBindings(configuration, "updateEvent", eventCommand,
                List.of("01.01", "Opening", "[]", 1, "operator", "192.0.2.1", 101L, 2L, 99L, 42L));
        assertBindings(configuration, "deleteEvent", new DeleteEventCommand(context, 99L),
                List.of("operator", "operator", "192.0.2.1", 101L, 2L, 99L));
        assertBindings(configuration, "deleteEventsForYear", new DeleteYearCommand(context, 42L),
                List.of("operator", "operator", "192.0.2.1", 101L, 2L, 42L));
        assertBindings(configuration, "deleteYear", new DeleteYearCommand(context, 42L),
                List.of("operator", "operator", "192.0.2.1", 101L, 2L, 42L, 101L, 2L, 42L));
    }

    private Configuration mapperConfiguration() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/official/about/history/HistoryMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration;
    }

    private void assertBindings(Configuration configuration, String method, Object command,
            List<Object> expected) throws Exception {
        var mappedStatement = configuration.getMappedStatement(HistoryMapper.class.getName() + "." + method);
        var boundSql = mappedStatement.getBoundSql(command);
        var statement = mock(PreparedStatement.class);
        configuration.newParameterHandler(mappedStatement, command, boundSql).setParameters(statement);
        assertThat(boundSql.getParameterMappings()).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Object value = expected.get(i);
            if (value instanceof Long number) {
                verify(statement).setLong(i + 1, number);
            } else if (value instanceof Integer number) {
                verify(statement).setInt(i + 1, number);
            } else {
                verify(statement).setString(i + 1, (String) value);
            }
        }
    }

    @Test
    void scopesQueriesAndMutationsEvenWhenBusinessKeysOverlap() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");

        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("history-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/official/about/history/HistoryMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String chatbotResource = "mapper/common/chatbot/provider/ChatbotHistoryMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(chatbotResource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, chatbotResource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    for (String file : new String[] { "com_corp.sql", "org_history_year.sql", "org_history_event.sql" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", file)));
                    }
                    statement.execute("""
                            INSERT INTO com_corp
                                (tenant_id, branch_id, corp_name, business_registration_number, chief_name, created_by)
                            VALUES (101, 1, 'A1', '101-1', 'test', 'test'),
                                   (101, 2, 'A2', '101-2', 'test', 'test'),
                                   (102, 1, 'B1', '102-1', 'test', 'test');
                            INSERT INTO org_history_year (tenant_id, branch_id, history_id, year_label, year_no, created_by)
                            VALUES (101, 1, 42, 'A1', 2020, 'test'), (101, 2, 42, 'A2', 2020, 'test'),
                                   (102, 1, 42, 'B1', 2020, 'test');
                            INSERT INTO org_history_event
                                (tenant_id, branch_id, event_id, history_id, event_date, description, created_by)
                            VALUES (101, 1, 99, 42, '01.01', 'A1', 'test'), (101, 2, 99, 42, '01.01', 'A2', 'test'),
                                   (102, 1, 99, 42, '01.01', 'B1', 'test');
                            """);
                    var mapper = session.getMapper(HistoryMapper.class);
                    var chatbotMapper = session.getMapper(ChatbotHistoryMapper.class);
                    var a1 = new TenantScope(101, 1);
                    var a2 = new TenantScope(101, 2);
                    var b1 = new TenantScope(102, 1);

                    assertThat(mapper.selectYears(a1)).extracting(HistoryYearDto::getYearLabel).containsExactly("A1");
                    assertThat(mapper.selectEvents(a2)).extracting(HistoryEventDto::getDescription).containsExactly("A2");
                    assertThat(chatbotMapper.selectHistory(a1))
                            .extracting(ChatbotHistoryMapper.HistoryRow::getDescription).containsExactly("A1");
                    assertThat(chatbotMapper.selectHistory(a2))
                            .extracting(ChatbotHistoryMapper.HistoryRow::getDescription).containsExactly("A2");
                    assertThat(chatbotMapper.selectHistory(b1))
                            .extracting(ChatbotHistoryMapper.HistoryRow::getDescription).containsExactly("B1");
                    var a1Context = context(a1, "operator", "127.0.0.1");
                    var year = mapper.selectYears(a1).getFirst();
                    year.setYearLabel("Changed");
                    assertThat(mapper.updateYear(saveYearCommand(a1Context, year)))
                            .isEqualTo(1);
                    var event = mapper.selectEvents(a1).getFirst();
                    event.setDescription("Changed");
                    assertThat(mapper.updateEvent(saveEventCommand(context(a1, "operator", null), event)))
                            .isEqualTo(1);
                    assertThat(mapper.selectYears(a2)).extracting(HistoryYearDto::getYearLabel).containsExactly("A2");
                    assertThat(mapper.selectEvents(b1)).extracting(HistoryEventDto::getDescription).containsExactly("B1");

                    var b1Context = context(b1, "operator", null);
                    assertThat(mapper.deleteYear(new DeleteYearCommand(b1Context, 42))).isZero();
                    assertThat(mapper.deleteEventsForYear(new DeleteYearCommand(b1Context, 42))).isEqualTo(1);
                    assertThat(mapper.deleteYear(new DeleteYearCommand(b1Context, 42))).isEqualTo(1);
                    assertThat(mapper.selectYears(b1)).isEmpty();
                    assertThat(mapper.selectEvents(a2)).hasSize(1);
                    var a1DeleteContext = context(a1, "operator", null);
                    assertThat(mapper.deleteEvent(new DeleteEventCommand(a1DeleteContext, 99))).isEqualTo(1);
                    assertThat(mapper.deleteEvent(new DeleteEventCommand(a1DeleteContext, 99))).isZero();
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM org_history_event
                            WHERE tenant_id = 101 AND branch_id = 1 AND event_id = 99
                              AND is_deleted AND deleted_at IS NOT NULL AND deleted_by = 'operator'
                              AND updated_at IS NOT NULL AND updated_by = 'operator'
                            """)) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getInt(1)).isEqualTo(1);
                    }

                    var newYear = new HistoryYearDto();
                    newYear.setYearLabel("2021");
                    newYear.setYearNo(2021);
                    newYear.setSortOrder(1);
                    var newYearCommand = saveYearCommand(a1Context, newYear);
                    assertThat(mapper.insertYear(newYearCommand)).isEqualTo(1);
                    assertThat(newYearCommand.getHistoryId()).isNotNull();
                    newYear.setHistoryId(newYearCommand.getHistoryId());
                    var newEvent = new HistoryEventDto();
                    newEvent.setHistoryId(newYear.getHistoryId());
                    newEvent.setEventDate("01.02");
                    newEvent.setDescription("New");
                    newEvent.setImages("[]");
                    newEvent.setSortOrder(1);
                    var newEventCommand = saveEventCommand(a1Context, newEvent);
                    assertThat(mapper.insertEvent(newEventCommand)).isEqualTo(1);
                    assertThat(newEventCommand.getEventId()).isNotNull();
                    newEvent.setEventId(newEventCommand.getEventId());
                    var a2Context = context(a2, "operator", null);
                    assertThat(mapper.deleteEvent(new DeleteEventCommand(a2Context, newEvent.getEventId()))).isZero();
                    newEvent.setHistoryId(42L);
                    newEvent.setEventId(null);
                    assertThat(mapper.insertEvent(saveEventCommand(b1Context, newEvent))).isZero();
                    newEvent.setHistoryId(newYear.getHistoryId() + 100000);
                    assertThat(mapper.insertEvent(saveEventCommand(a2Context, newEvent))).isZero();
                    assertThat(newEvent.getEventId()).isNull();
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
