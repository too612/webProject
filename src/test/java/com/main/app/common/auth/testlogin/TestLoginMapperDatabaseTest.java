package com.main.app.common.auth.testlogin;

import java.io.InputStream;
import java.sql.DriverManager;
import java.util.ArrayList;

import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TestLoginMapperDatabaseTest {
    @Test
    void scopedListUsesUseFlagAndIndependentLock() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable database");
        var source = new UnpooledDataSource("org.postgresql.Driver", url,
                System.getenv("TENANT_TEST_DB_USER"), System.getenv("TENANT_TEST_DB_PASSWORD"));
        var configuration = new Configuration(new Environment("test-login-fixture", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/common/auth/testlogin/TestLoginMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        try (var connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement();
                    var session = new SqlSessionFactoryBuilder().build(configuration).openSession(connection)) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE sys_user (
                              tenant_id bigint, branch_id bigint, user_id text, user_name text, employee_no text,
                              use_yn char(1), is_deleted boolean, lock_expires_at timestamptz);
                            CREATE TEMP TABLE hrm_person (
                              tenant_id bigint, branch_id bigint, employee_no text, dept_cd text, is_deleted boolean);
                            CREATE TEMP TABLE hrm_org_dept (
                              tenant_id bigint, branch_id bigint, dept_cd text, dept_nm text, reorg_key text,
                              use_yn char(1), is_deleted boolean);
                            CREATE TEMP TABLE hrm_org_reorg (
                              tenant_id bigint, branch_id bigint, reorg_key text, conf_yn char(1), use_yn char(1),
                              is_deleted boolean, reorg_dt date, reg_dtm timestamptz);
                            INSERT INTO sys_user VALUES
                              (1,1,'active','Active',NULL,'Y',false,NULL),
                              (1,1,'inactive','Inactive',NULL,'N',false,now() - interval '1 minute'),
                              (1,1,'locked','Locked',NULL,'Y',false,now() + interval '1 minute'),
                              (1,1,'expired','Expired',NULL,'Y',false,now() - interval '1 minute'),
                              (1,1,'deleted','Deleted',NULL,'Y',true,NULL),
                              (1,2,'other','Other',NULL,'Y',false,NULL);
                            """);
                    var mapper = session.getMapper(TestLoginMapper.class);
                    var rows = mapper.selectUsers(new TenantScope(1, 1), "", "", 0);
                    assertThat(rows).hasSize(5);
                    assertThat(rows).extracting(TestLoginMapper.User::accountState)
                            .containsExactly("active", "deleted", "active", "inactive", "locked");
                    assertThat(rows.stream().filter(TestLoginMapper.User::selectable)).hasSize(2);
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void showsAllScopedAccountsAndOnlyAllowsActiveUnlockedAccounts() throws Exception {
        String url = System.getenv("LOCAL_TEST_LOGIN_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a local PostgreSQL database");
        String user = System.getenv("LOCAL_TEST_LOGIN_DB_USER");
        String password = System.getenv("LOCAL_TEST_LOGIN_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("test-login-readonly", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/common/auth/testlogin/TestLoginMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setReadOnly(true);
            try (var statement = connection.createStatement();
                    var result = statement.executeQuery("""
                            SELECT tenant_id, branch_id, count(*),
                                   count(*) FILTER (WHERE NOT is_deleted AND use_yn = 'Y'
                                       AND (lock_expires_at IS NULL OR lock_expires_at <= CURRENT_TIMESTAMP))
                            FROM sys_user GROUP BY tenant_id, branch_id ORDER BY count(*) DESC LIMIT 1
                            """)) {
                assertThat(result.next()).as("database contains a user scope").isTrue();
                var scope = new TenantScope(result.getLong(1), result.getLong(2));
                long total = result.getLong(3);
                long selectable = result.getLong(4);
                try (var session = factory.openSession(connection)) {
                    var mapper = session.getMapper(TestLoginMapper.class);
                    assertThat(mapper.countUsers(scope, "", "")).isEqualTo(total);
                    var rows = new ArrayList<TestLoginMapper.User>();
                    for (int offset = 0; offset < total; offset += 30) {
                        var page = mapper.selectUsers(scope, "", "", offset);
                        rows.addAll(page);
                    }
                    assertThat(rows.size()).isEqualTo(total);
                    assertThat(rows.stream().filter(TestLoginMapper.User::selectable).count()).isEqualTo(selectable);
                    assertThat(rows).allMatch(row -> row.selectable() == "active".equals(row.accountState()));
                    String name = rows.getFirst().userName();
                    long matching = mapper.countUsers(scope, name, "");
                    long fetched = 0;
                    for (int offset = 0; offset < matching; offset += 30) {
                        fetched += mapper.selectUsers(scope, name, "", offset).size();
                    }
                    assertThat(fetched).isEqualTo(matching);
                    assertThat(mapper.countUsers(new TenantScope(Long.MAX_VALUE, Long.MAX_VALUE), "", "")).isZero();
                    assertThat(mapper.countUsers(scope, "NO_SUCH_USER_123456", "")).isZero();
                    assertThat(mapper.selectUsers(scope, "NO_SUCH_USER_123456", "", 0)).isEmpty();
                    assertThat(mapper.countCorps("NO_SUCH_CORP_123456", "")).isZero();
                    assertThat(mapper.selectCorps("NO_SUCH_CORP_123456", "", 0)).isEmpty();
                }
            }
        }
    }
}
