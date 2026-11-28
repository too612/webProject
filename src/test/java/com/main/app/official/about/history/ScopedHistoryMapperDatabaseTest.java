package com.main.app.official.about.history;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantScope;
import com.main.app.common.chatbot.provider.ChatbotHistoryMapper;
import com.main.app.official.about.history.dto.HistoryEventDto;
import com.main.app.official.about.history.dto.HistoryYearDto;

import static org.assertj.core.api.Assertions.assertThat;

class ScopedHistoryMapperDatabaseTest {
    @Test
    void scopesQueriesAndMutationsEvenWhenBusinessKeysOverlap() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");

        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("history-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/official/about/history/ScopedHistoryMapper.xml";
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
                    var mapper = session.getMapper(ScopedHistoryMapper.class);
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
                    var year = mapper.selectYears(a1).getFirst();
                    year.setYearLabel("Changed");
                    assertThat(mapper.updateYear(a1, year, "operator", "127.0.0.1")).isEqualTo(1);
                    var event = mapper.selectEvents(a1).getFirst();
                    event.setDescription("Changed");
                    assertThat(mapper.updateEvent(a1, event, "operator", null)).isEqualTo(1);
                    assertThat(mapper.selectYears(a2)).extracting(HistoryYearDto::getYearLabel).containsExactly("A2");
                    assertThat(mapper.selectEvents(b1)).extracting(HistoryEventDto::getDescription).containsExactly("B1");

                    assertThat(mapper.deleteYear(b1, 42, "operator", null)).isZero();
                    assertThat(mapper.lockYear(b1, 42)).isEqualTo(42L);
                    assertThat(mapper.deleteEventsForYear(b1, 42, "operator", null)).isEqualTo(1);
                    assertThat(mapper.deleteYear(b1, 42, "operator", null)).isEqualTo(1);
                    assertThat(mapper.selectYears(b1)).isEmpty();
                    assertThat(mapper.selectEvents(a2)).hasSize(1);
                    assertThat(mapper.deleteEvent(a1, 99, "operator", null)).isEqualTo(1);
                    assertThat(mapper.deleteEvent(a1, 99, "operator", null)).isZero();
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
                    assertThat(mapper.insertYear(a1, newYear, "operator", null)).isEqualTo(1);
                    assertThat(newYear.getHistoryId()).isNotNull();
                    var newEvent = new HistoryEventDto();
                    newEvent.setHistoryId(newYear.getHistoryId());
                    newEvent.setEventDate("01.02");
                    newEvent.setDescription("New");
                    newEvent.setImages("[]");
                    newEvent.setSortOrder(1);
                    assertThat(mapper.insertEvent(a1, newEvent, "operator", null)).isEqualTo(1);
                    assertThat(newEvent.getEventId()).isNotNull();
                    assertThat(mapper.deleteEvent(a2, newEvent.getEventId(), "operator", null)).isZero();
                    newEvent.setHistoryId(42L);
                    newEvent.setEventId(null);
                    assertThat(mapper.insertEvent(b1, newEvent, "operator", null)).isZero();
                    newEvent.setHistoryId(newYear.getHistoryId() + 100000);
                    assertThat(mapper.insertEvent(a2, newEvent, "operator", null)).isZero();
                    assertThat(newEvent.getEventId()).isNull();
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
