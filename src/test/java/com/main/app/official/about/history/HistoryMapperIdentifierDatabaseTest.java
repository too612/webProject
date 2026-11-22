package com.main.app.official.about.history;

import java.io.InputStream;
import java.sql.DriverManager;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HistoryMapperIdentifierDatabaseTest {
    @Test
    void legacyQueryReturnsEventIdentifier() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("history-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/official/about/history/HistoryMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE com_history (
                                history_id bigint, year_label varchar(10), year_no integer,
                                use_yn char(1), sort_order integer
                            ) ON COMMIT DROP;
                            CREATE TEMP TABLE com_history_event (
                                event_id bigint, history_id bigint, event_date varchar(10), description varchar(500),
                                images jsonb, use_yn char(1), sort_order integer
                            ) ON COMMIT DROP;
                            INSERT INTO com_history VALUES (42, '2020', 2020, 'Y', 1);
                            INSERT INTO com_history_event VALUES (9223372036854775806, 42, '01.01', 'Event', '[]', 'Y', 1);
                            """);
                    var mapper = session.getMapper(HistoryMapper.class);
                    assertThat(mapper.selectHistoryYears().getFirst().getHistoryId()).isEqualTo(42L);
                    assertThat(mapper.selectHistoryEvents().getFirst().getEventId()).isEqualTo(Long.MAX_VALUE - 1);
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
