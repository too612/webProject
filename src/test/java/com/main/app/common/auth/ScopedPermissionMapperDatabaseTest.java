package com.main.app.common.auth;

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

import static org.assertj.core.api.Assertions.assertThat;

class ScopedPermissionMapperDatabaseTest {
    @Test
    void permissionsUseOnlyActiveRecordsInTheExactBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");

        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("permission-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/auth/ScopedPermissionMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    for (String file : new String[] { "sys_user.sql", "sys_role_definition.sql",
                            "sys_program_definition.sql", "sys_program_role_permission.sql",
                            "sys_user_role_assignment.sql" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", file)));
                    }
                    statement.execute("""
                            CREATE TEMP TABLE com_corp (tenant_id bigint, branch_id bigint, is_active boolean, is_deleted boolean);
                            INSERT INTO com_corp VALUES (101,1,true,false), (101,2,true,false), (102,1,true,false);
                            INSERT INTO sys_user (tenant_id, branch_id, user_seq, user_id, password_hash, user_name, email, created_by)
                            VALUES (101, 1, 42, 'same', 'fake', 'A1', 'test@example.test', 'test'),
                                   (101, 2, 42, 'same', 'fake', 'A2', 'test@example.test', 'test'),
                                   (102, 1, 42, 'same', 'fake', 'B1', 'test@example.test', 'test');
                            UPDATE sys_user SET use_yn = 'Y';
                            UPDATE sys_user SET use_yn = 'Y';
                            INSERT INTO sys_role_definition (tenant_id, branch_id, role_id, role_name, created_by)
                            VALUES (101, 1, 'reader', 'Reader', 'test'), (101, 1, 'writer', 'Writer', 'test'),
                                   (101, 2, 'reader', 'Reader', 'test'), (102, 1, 'reader', 'Reader', 'test');
                            INSERT INTO sys_program_definition (tenant_id, branch_id, program_id, program_name, category_code, created_by)
                            VALUES (101, 1, 'page', 'A1', 'TEST', 'test'), (101, 2, 'page', 'A2', 'TEST', 'test'),
                                   (102, 1, 'page', 'B1', 'TEST', 'test');
                            INSERT INTO sys_user_role_assignment (tenant_id, branch_id, user_seq, role_id, created_by)
                            VALUES (101, 1, 42, 'reader', 'test'), (101, 1, 42, 'writer', 'test'),
                                   (101, 2, 42, 'reader', 'test'), (102, 1, 42, 'reader', 'test');
                            INSERT INTO sys_program_role_permission
                                (tenant_id, branch_id, role_id, program_id, can_read, can_write, is_open, created_by)
                            VALUES (101, 1, 'reader', 'page', true, false, true, 'test'),
                                   (101, 1, 'writer', 'page', false, true, true, 'test'),
                                   (101, 2, 'reader', 'page', false, true, true, 'test'),
                                   (102, 1, 'reader', 'page', true, true, false, 'test');
                            """);
                    var mapper = session.getMapper(ScopedPermissionMapper.class);
                    var a1 = new TenantScope(101, 1);
                    var a2 = new TenantScope(101, 2);
                    var b1 = new TenantScope(102, 1);

                    assertThat(mapper.selectRoleIds(a1, 42)).containsExactly("reader", "writer");
                    var a1Permission = mapper.selectPermissions(a1, 42).getFirst();
                    assertThat(a1Permission.getProgramName()).isEqualTo("A1");
                    assertThat(a1Permission.getCanRead()).isTrue();
                    assertThat(a1Permission.getCanWrite()).isTrue();
                    assertThat(a1Permission.getIsOpen()).isTrue();
                    var a2Permission = mapper.selectPermissions(a2, 42).getFirst();
                    assertThat(a2Permission.getProgramName()).isEqualTo("A2");
                    assertThat(a2Permission.getCanRead()).isFalse();
                    assertThat(a2Permission.getCanWrite()).isTrue();
                    assertThat(mapper.selectPermissions(b1, 42)).isEmpty();
                    assertThat(mapper.selectRoleIds(a1, 999)).isEmpty();

                    statement.execute("UPDATE sys_role_definition SET is_active = false WHERE tenant_id = 101 AND branch_id = 1 AND role_id = 'writer'");
                    session.clearCache();
                    assertThat(mapper.selectRoleIds(a1, 42)).containsExactly("reader");
                    assertThat(mapper.selectPermissions(a1, 42).getFirst().getCanWrite()).isFalse();
                    statement.execute("UPDATE sys_user SET use_yn = 'N' WHERE tenant_id = 101 AND branch_id = 1 AND user_seq = 42");
                    session.clearCache();
                    assertThat(mapper.selectRoleIds(a1, 42)).isEmpty();
                    assertThat(mapper.selectPermissions(a1, 42)).isEmpty();
                    assertThat(mapper.selectPermissions(a2, 42)).hasSize(1);
                    statement.execute("""
                            UPDATE sys_program_role_permission
                            SET is_deleted = true, deleted_at = now(), deleted_by = 'test'
                            WHERE tenant_id = 101 AND branch_id = 2 AND role_id = 'reader'
                            """);
                    session.clearCache();
                    assertThat(mapper.selectPermissions(a2, 42)).isEmpty();
                    assertThat(mapper.selectRoleIds(a2, 42)).containsExactly("reader");
                    statement.execute("""
                            UPDATE sys_program_role_permission
                            SET is_deleted = false, deleted_at = NULL, deleted_by = NULL
                            WHERE tenant_id = 101 AND branch_id = 2 AND role_id = 'reader';
                            UPDATE sys_program_definition SET is_active = false
                            WHERE tenant_id = 101 AND branch_id = 2 AND program_id = 'page'
                            """);
                    session.clearCache();
                    assertThat(mapper.selectPermissions(a2, 42)).isEmpty();
                    statement.execute("""
                            UPDATE sys_program_definition SET is_active = true
                            WHERE tenant_id = 101 AND branch_id = 2 AND program_id = 'page';
                            UPDATE com_corp SET is_active = false WHERE tenant_id = 101 AND branch_id = 2
                            """);
                    session.clearCache();
                    assertThat(mapper.selectRoleIds(a2, 42)).isEmpty();
                    statement.execute("UPDATE com_corp SET is_active = true WHERE tenant_id = 101 AND branch_id = 2");
                    session.clearCache();
                    assertThat(mapper.selectPermissions(a2, 42)).hasSize(1);
                    statement.execute("UPDATE com_corp SET is_active = false WHERE tenant_id = 101");
                    session.clearCache();
                    assertThat(mapper.selectPermissions(a2, 42)).isEmpty();
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
