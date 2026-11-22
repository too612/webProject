package com.main.app.common.tenant;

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

class TenantDomainMapperDatabaseTest {
    @Test
    void lookupRequiresAnActiveCorporateScope() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");

        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("tenant-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/tenant/TenantDomainMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.executeUpdate("""
                            INSERT INTO com_corp (
                                tenant_id, branch_id, domain_name, corp_name, business_registration_number,
                                chief_name, created_by
                            )
                            VALUES (101, 2, 'branch.example.test', 'Branch', 'test-101-2', 'Test', 'test'),
                                   (102, 1, 'other.example.test', 'Other', 'test-102-1', 'Test', 'test')
                            """);
                    var mapper = session.getMapper(TenantDomainMapper.class);
                    assertThat(mapper.selectActiveScopeByDomain("branch.example.test"))
                            .isEqualTo(new TenantScope(101, 2));
                    assertThat(mapper.selectActiveScopeByDomain("other.example.test"))
                            .isEqualTo(new TenantScope(102, 1));
                    assertThat(mapper.selectActiveScopeByDomain("unknown.example.test")).isNull();

                    statement.executeUpdate("UPDATE com_corp SET is_active = false WHERE tenant_id = 101 AND branch_id = 2");
                    session.clearCache();
                    assertThat(mapper.selectActiveScopeByDomain("branch.example.test")).isNull();
                    statement.executeUpdate("UPDATE com_corp SET is_active = true WHERE tenant_id = 101 AND branch_id = 2");
                    statement.executeUpdate("""
                            UPDATE com_corp SET is_deleted = true, deleted_at = now(), deleted_by = 'test'
                            WHERE tenant_id = 101 AND branch_id = 2
                            """);
                    session.clearCache();
                    assertThat(mapper.selectActiveScopeByDomain("branch.example.test")).isNull();
                    statement.executeUpdate("""
                            UPDATE com_corp SET is_deleted = false, deleted_at = NULL, deleted_by = NULL
                            WHERE tenant_id = 101 AND branch_id = 2
                            """);
                    statement.executeUpdate("UPDATE com_corp SET is_active = false WHERE tenant_id = 101 AND branch_id = 2");
                    session.clearCache();
                    assertThat(mapper.selectActiveScopeByDomain("branch.example.test")).isNull();
                    statement.executeUpdate("UPDATE com_corp SET is_active = true WHERE tenant_id = 101 AND branch_id = 2");
                    session.clearCache();
                    assertThat(mapper.selectActiveScopeByDomain("branch.example.test"))
                            .isEqualTo(new TenantScope(101, 2));
                    assertThat(mapper.selectActiveScopeByDomain("other.example.test"))
                            .isEqualTo(new TenantScope(102, 1));
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
