package com.main.app.system.config.code;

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
import com.main.app.system.config.code.dto.CodeDefinitionDto;

import static org.assertj.core.api.Assertions.assertThat;

class ScopedCodeMapperDatabaseTest {
    @Test
    void codeHierarchyAndChangesStayInTheirBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("code-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/system/config/code/ScopedCodeMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute(Files.readString(Path.of("docs", "table_prerequisites.sql")));
                    for (String ddl : new String[] { "com_corp", "com_code" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", ddl + ".sql")));
                    }
                    statement.execute("""
                            INSERT INTO com_corp (tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
                            VALUES (101,1,'A1','test-101-1','Test','test'),
                                   (101,2,'A2','test-101-2','Test','test'),
                                   (102,1,'B1','test-102-1','Test','test');
                            """);
                    var mapper = session.getMapper(ScopedCodeMapper.class);
                    var a1 = new TenantScope(101, 1);
                    var a2 = new TenantScope(101, 2);
                    var b1 = new TenantScope(102, 1);
                    for (TenantScope scope : new TenantScope[] { a1, a2, b1 }) {
                        var root = code("000", "000", "Root");
                        assertThat(mapper.setCreate(scope, root, "creator", "127.0.0.1")).isEqualTo(1);
                        var row = code("105", "000", "Type-" + scope);
                        row.setExtra10("preserved");
                        assertThat(mapper.setCreate(scope, row, "creator", null)).isEqualTo(1);
                    }
                    var row = mapper.getInfo(a1, "105");
                    assertThat(row.getExtra10()).isEqualTo("preserved");
                    assertThat(row.isActive()).isTrue();
                    row.setCodeName("Changed");
                    assertThat(mapper.setUpdate(a1, row, "editor", "127.0.0.2")).isEqualTo(1);
                    assertThat(mapper.getInfo(a2, "105").getCodeName()).isNotEqualTo("Changed");
                    assertThat(mapper.getInfo(b1, "105").getCodeName()).isNotEqualTo("Changed");
                    assertThat(mapper.setCreate(a1, code("105-010", "105", "Child"), "creator", null)).isEqualTo(1);
                    assertThat(mapper.delRemove(a1, "105", "editor", null)).isZero();
                    assertThat(mapper.delRemove(a1, "000", "editor", null)).isZero();
                    assertThat(mapper.selectChildren(a1, "105")).hasSize(1);
                    assertThat(mapper.getInfo(a2, "105-010")).isNull();
                    var missing = code("105-010", "105", "No row");
                    assertThat(mapper.setUpdate(a2, missing, "editor", null)).isZero();
                    assertThat(mapper.delRemove(b1, "105-010", "editor", null)).isZero();
                    assertThat(mapper.delRemove(a1, "105-010", "editor", null)).isEqualTo(1);
                    assertThat(mapper.selectChildren(a1, "105")).isEmpty();
                    assertThat(mapper.delRemove(a1, "105", "editor", "127.0.0.2")).isEqualTo(1);
                    assertThat(mapper.getInfo(a1, "105")).isNull();
                    assertThat(mapper.selectChildren(a2, "000")).hasSize(1);
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM com_code
                            WHERE tenant_id = 101 AND branch_id = 1 AND code = '105'
                                AND is_deleted AND use_yn='N' AND deleted_at IS NOT NULL AND deleted_by = 'editor'
                                AND created_by = 'creator' AND created_ip IS NULL
                                AND updated_by = 'editor' AND updated_at IS NOT NULL AND updated_ip = '127.0.0.2'::inet
                            """)) {
                        result.next();
                        assertThat(result.getInt(1)).isEqualTo(1);
                    }
                    statement.execute("INSERT INTO com_code (tenant_id,branch_id,code,code_name,parent_code,created_by) "
                            + "VALUES (101,1,'999','Only A1','000','test')");
                    statement.execute("INSERT INTO com_code (tenant_id,branch_id,code,code_name,parent_code,created_by) "
                            + "VALUES (101,2,'999-001','Unresolved parent allowed','999','test')");
                    statement.execute("SET CONSTRAINTS ALL IMMEDIATE");
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM com_code
                            WHERE tenant_id = 101 AND branch_id = 2 AND code = '999-001' AND parent_code = '999'
                            """)) {
                        result.next();
                        assertThat(result.getInt(1)).isEqualTo(1);
                    }
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    private static CodeDefinitionDto code(String code, String parent, String name) {
        var row = new CodeDefinitionDto();
        row.setCode(code);
        row.setParentCode(parent);
        row.setCodeName(name);
        row.setActive(true);
        return row;
    }
}
