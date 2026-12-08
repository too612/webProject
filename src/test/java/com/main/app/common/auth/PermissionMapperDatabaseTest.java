package com.main.app.common.auth;

import com.main.app.common.auth.dto.PermissionRequest;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionMapperDatabaseTest {
    @Test
    void permissionsUnionRolesAndDirectGrantsWithoutInheritanceOrCrossBranchAccess() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("permission-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/auth/PermissionMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    for (String file : new String[] {"sys_user.sql", "sys_role.sql", "sys_program.sql",
                            "sys_program_action.sql", "sys_role_program_action.sql", "sys_user_program_action.sql",
                            "sys_user_role.sql", "sys_permission_history.sql"}) {
                        statement.execute(Files.readString(Path.of("docs", "table", file)));
                    }
                    statement.execute("""
                            CREATE TEMP TABLE com_corp (tenant_id bigint, branch_id bigint, is_active boolean, is_deleted boolean);
                            INSERT INTO com_corp VALUES (101,1,true,false),(101,2,true,false),(102,1,true,false);
                            INSERT INTO sys_user (tenant_id,branch_id,user_seq,user_id,password_hash,user_name,email,use_yn,created_by)
                            VALUES (101,1,42,'same','fake','A1','a@test.invalid','Y','test'),
                                   (101,2,42,'same','fake','A2','a@test.invalid','Y','test'),
                                   (102,1,42,'same','fake','B1','a@test.invalid','Y','test');
                            INSERT INTO sys_role (tenant_id,branch_id,role_id,role_name,reg_user)
                            VALUES (101,1,'reader','Reader','test'),(101,1,'writer','Writer','test'),
                                   (101,1,'child','Child','test'),(101,1,'grandchild','Grandchild','test'),
                                   (101,1,'central','Central','test'),(101,2,'reader','Reader','test'),(102,1,'reader','Reader','test');
                            UPDATE sys_role SET parent_role_id = 'reader' WHERE role_id IN ('child','central');
                            UPDATE sys_role SET parent_role_id = 'child' WHERE role_id = 'grandchild';
                            UPDATE sys_role SET is_permission_admin = true WHERE role_id = 'central';
                            INSERT INTO sys_program (tenant_id,branch_id,program_id,program_name,category_code,reg_user)
                            VALUES (101,1,'page','A1','TEST','test'),(101,2,'page','A2','TEST','test'),(102,1,'page','B1','TEST','test');
                            INSERT INTO sys_program_action (tenant_id,branch_id,program_id,action_code,action_name,is_active,created_by)
                            SELECT tenant_id,branch_id,program_id,code,code,code != 'EXPORT_PDF','test' FROM sys_program
                            CROSS JOIN (VALUES ('READ'),('CREATE'),('DELETE'),('EXPORT_PDF')) a(code);
                            INSERT INTO sys_user_role (tenant_id,branch_id,user_id,role_id,reg_user)
                            VALUES (101,1,'same','reader','test'),(101,1,'same','writer','test'),
                                   (101,2,'same','reader','test'),(102,1,'same','reader','test');
                            INSERT INTO sys_role_program_action
                                (tenant_id,branch_id,role_id,program_id,action_code,is_allowed,created_by)
                            VALUES (101,1,'reader','page','READ',false,'test'),(101,1,'writer','page','READ',true,'test'),
                                   (101,1,'writer','page','CREATE',true,'test'),(101,1,'child','page','DELETE',true,'test'),
                                   (101,2,'reader','page','READ',true,'test'),(102,1,'reader','page','CREATE',true,'test');
                            INSERT INTO sys_user_program_action
                                (tenant_id,branch_id,user_seq,program_id,action_code,is_allowed,created_by)
                            VALUES (101,1,42,'page','EXPORT_PDF',true,'test');
                            """);
                    var mapper = session.getMapper(PermissionMapper.class);
                    var a = new TenantScope(101, 1);
                    var otherBranch = new TenantScope(101, 2);
                    var otherTenant = new TenantScope(102, 1);
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same"))
                            .extracting("actionCode").containsExactly("CREATE", "READ");
                    assertThat(mapper.selectEffectivePermissionsByUserId(otherBranch, "same"))
                            .extracting("actionCode").containsExactly("READ");
                    assertThat(mapper.selectEffectivePermissionsByUserId(otherTenant, "same"))
                            .extracting("actionCode").containsExactly("CREATE");
                    assertThat(mapper.selectAssignableRoles(a, "same")).isEmpty();
                    statement.execute("UPDATE sys_role SET can_assign_children = true WHERE tenant_id=101 AND branch_id=1 AND role_id='reader'");
                    session.clearCache();
                    assertThat(mapper.canAssignRole(a, "same", "child")).isTrue();
                    assertThat(mapper.canAssignRole(a, "same", "grandchild")).isFalse();
                    assertThat(mapper.canAssignRole(a, "same", "central")).isFalse();
                    assertThat(mapper.selectAssignableRoles(a, "same")).extracting(row -> row.get("roleId")).containsExactly("child");
                    assertThat(mapper.selectPermissionAdmin(a, "same")).isFalse();
                    statement.execute("UPDATE sys_program_action SET is_active=true WHERE tenant_id=101 AND branch_id=1 AND action_code='EXPORT_PDF'");
                    session.clearCache();
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same"))
                            .extracting("actionCode").containsExactly("CREATE", "EXPORT_PDF", "READ");
                    statement.execute("UPDATE sys_role SET is_active=false WHERE tenant_id=101 AND branch_id=1 AND role_id='writer'");
                    session.clearCache();
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same")).extracting("actionCode").containsExactly("EXPORT_PDF");
                    statement.execute("UPDATE sys_program SET open_status_code='DEVELOPMENT' WHERE tenant_id=101 AND branch_id=1");
                    session.clearCache();
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same")).isEmpty();
                    statement.execute("UPDATE sys_program SET open_status_code='ACTIVE' WHERE tenant_id=101 AND branch_id=1");
                    statement.execute("UPDATE com_corp SET is_active=false WHERE tenant_id=101 AND branch_id=1");
                    session.clearCache();
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same")).isEmpty();
                    assertThat(mapper.selectActiveUserSeq(a, "same")).isNull();
                    assertThat(mapper.selectEffectivePermissionsByUserId(otherBranch, "same")).hasSize(1);
                    statement.execute("UPDATE com_corp SET is_active=true WHERE tenant_id=101 AND branch_id=1");
                    session.clearCache();
                    assertThat(mapper.lockScope(a)).isEqualTo(1);
                    assertThat(mapper.setProgramAction(a, "page", "EXPORT_PDF",
                            new PermissionRequest.ProgramAction("PDF", false, "Disable"), "user:42")).isEqualTo(1);
                    assertThat(mapper.setRoleAction(a, "reader", "page", "READ", true, "user:42")).isEqualTo(1);
                    assertThat(mapper.setUserAction(a, "same", "page", "EXPORT_PDF", false, "user:42")).isEqualTo(1);
                    assertThat(mapper.setUserRole(a, "same", "child", true, "user:42")).isEqualTo(1);
                    assertThat(mapper.selectState(a, "role-action", "page", "reader", null, "READ")).contains("\"is_allowed\": true");
                    assertThat(mapper.insertHistory(a, "role-action", "reader/page/READ", null, "{\"allowed\":true}", "Test", "user:42")).isEqualTo(1);
                    assertThat(mapper.selectHistory(a, null, 50)).hasSize(1);
                    assertThat(mapper.selectHistory(otherBranch, null, 50)).isEmpty();
                    assertThat(mapper.selectCatalog(a, "role-action")).isNotEmpty();
                    statement.execute("UPDATE sys_user SET lock_expires_at = now() + interval '1 day' WHERE tenant_id=101 AND branch_id=1");
                    session.clearCache();
                    assertThat(mapper.selectRoleIdsByUserId(a, "same")).isEmpty();
                    assertThat(mapper.selectEffectivePermissionsByUserId(a, "same")).isEmpty();
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
