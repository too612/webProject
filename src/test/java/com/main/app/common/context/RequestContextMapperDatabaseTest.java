package com.main.app.common.context;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;

import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class RequestContextMapperDatabaseTest {
    @Test
    void contextUserIsScopedAndRequiresAnActiveUnlockedAccount() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("request-context", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/context/RequestContextMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TEMP TABLE sys_user (
                            tenant_id bigint, branch_id bigint, user_id text, employee_no text,
                            use_yn char(1), is_deleted boolean, lock_expires_at timestamptz
                        );
                        INSERT INTO sys_user VALUES
                            (101,1,'same','EMP-A','Y',false,NULL),
                            (101,2,'same',NULL,'Y',false,NULL),
                            (102,1,'same','EMP-C','Y',false,NULL),
                            (101,1,'disabled','EMP','N',false,NULL),
                            (101,1,'deleted','EMP','Y',true,NULL),
                            (101,1,'locked','EMP','Y',false,CURRENT_TIMESTAMP + INTERVAL '1 hour'),
                            (101,1,'expired','EMP','Y',false,CURRENT_TIMESTAMP - INTERVAL '1 hour')
                        """);
                var mapper = session.getMapper(RequestContextMapper.class);
                var first = new TenantScope(101, 1);
                assertThat(mapper.selectContextUser(first, "same")).isEqualTo(new RequestContextMapper.ContextUser("same", "EMP-A"));
                assertThat(mapper.selectContextUser(new TenantScope(101, 2), "same")).isEqualTo(new RequestContextMapper.ContextUser("same", null));
                assertThat(mapper.selectContextUser(new TenantScope(102, 1), "same").employeeNo()).isEqualTo("EMP-C");
                assertThat(mapper.selectContextUser(new TenantScope(103, 1), "same")).isNull();
                assertThat(mapper.selectContextUser(first, "disabled")).isNull();
                assertThat(mapper.selectContextUser(first, "deleted")).isNull();
                assertThat(mapper.selectContextUser(first, "locked")).isNull();
                assertThat(mapper.selectContextUser(first, "expired").employeeNo()).isEqualTo("EMP");
                session.rollback();
            }
        }
    }
}
