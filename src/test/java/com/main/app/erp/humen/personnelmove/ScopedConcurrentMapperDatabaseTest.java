package com.main.app.erp.humen.personnelmove;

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
import com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.Person;

import static org.assertj.core.api.Assertions.assertThat;

class ScopedConcurrentMapperDatabaseTest {
    @Test
    void concurrentRowsAndNumberAllocationStayInTheirBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");

        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("concurrent-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/erp/humen/personnelmove/ScopedConcurrentMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    for (String ddl : new String[] {
                            "docs/table_prerequisites.sql", "docs/table/com_corp.sql",
                            "docs/table/com_code.sql",
                            "docs/table/hrm_person.sql", "docs/table/hrm_person_concurrent.sql" }) {
                        statement.execute(Files.readString(Path.of(ddl)));
                    }
                    statement.execute("""
                            INSERT INTO com_corp (tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
                            VALUES (101,1,'A1','test-101-1','Test','test'),
                                   (101,2,'A2','test-101-2','Test','test'),
                                   (102,1,'B1','test-102-1','Test','test');
                            INSERT INTO hrm_person
                                (tenant_id, branch_id, person_key, employee_no, name_ko, created_by)
                            VALUES (101, 1, repeat('a', 80), 'same', 'A1', 'test'),
                                   (101, 2, repeat('a', 80), 'same', 'A2', 'test'),
                                   (102, 1, repeat('a', 80), 'same', 'B1', 'test');
                            """);
                    var mapper = session.getMapper(ScopedConcurrentMapper.class);
                    var a1 = new TenantScope(101, 1);
                    var a2 = new TenantScope(101, 2);
                    var b1 = new TenantScope(102, 1);

                    for (TenantScope scope : new TenantScope[] { a1, a2, b1 }) {
                        Person employee = mapper.lockEmployee(scope, "a".repeat(80));
                        assertThat(employee).isNotNull();
                        assertThat(employee.getNextConcurrentNumber()).isEqualTo(1);
                        assertThat(mapper.advanceConcurrentNumber(scope, employee.getPersonKey(), 1, "operator", null))
                                .isEqualTo(1);
                        assertThat(mapper.advanceConcurrentNumber(scope, employee.getPersonKey(), 1, "operator", null))
                                .isZero();
                        Person concurrent = new Person();
                        concurrent.setPersonKey(employee.getPersonKey());
                        concurrent.setConcurrentKey("b".repeat(80));
                        concurrent.setNextConcurrentNumber(1);
                        assertThat(mapper.insertConcurrent(scope, concurrent, "operator", null)).isEqualTo(1);
                        assertThat(mapper.selectConcurrent(scope, employee.getPersonKey())).hasSize(1);
                        assertThat(mapper.selectConcurrent(scope, employee.getPersonKey()).get(0).getEmployeeNo())
                                .isEqualTo("same_1");
                    }

                    assertThat(mapper.selectConcurrent(new TenantScope(101, 2), "a".repeat(80))).hasSize(1);
                    assertThat(mapper.deleteConcurrent(a1, "a".repeat(80), "b".repeat(80), "operator", null)).isEqualTo(1);
                    assertThat(mapper.selectConcurrent(a1, "a".repeat(80))).isEmpty();
                    assertThat(mapper.selectConcurrent(a2, "a".repeat(80))).hasSize(1);
                    assertThat(mapper.deleteConcurrent(a1, "a".repeat(80), "b".repeat(80), "operator", null)).isZero();
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM hrm_person_concurrent
                            WHERE tenant_id = 101 AND branch_id = 1 AND is_deleted
                              AND deleted_at IS NOT NULL AND deleted_by = 'operator'
                              AND updated_at IS NOT NULL AND updated_by = 'operator'
                            """)) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getInt(1)).isEqualTo(1);
                    }
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
