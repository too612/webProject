package com.main.app.erp.humen.personnelmove;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;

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
import com.main.app.erp.humen.personnelmove.dto.ScopedAssignmentDto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScopedAssignmentMapperDatabaseTest {
    @Test
    void assignmentsPreserveScopeOrderingVersionsAndAudit() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("assignment-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        for (String resource : new String[] { "mapper/erp/humen/personnelmove/ScopedAssignmentMapper.xml",
                "mapper/erp/humen/personnelmove/ScopedConcurrentMapper.xml" }) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute(Files.readString(Path.of("docs", "table_prerequisites.sql")));
                    for (String ddl : new String[] { "com_corp", "com_code",
                            "hrm_person", "hrm_person_concurrent", "hrm_org_reorg", "hrm_org_dept",
                            "sys_country", "hrm_person_assignment" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", ddl + ".sql")));
                    }
                    String references = Files.readString(Path.of("docs", "tenant_hrm_assignment_references.sql"));
                    statement.execute(references.substring(references.indexOf("LOCK TABLE"), references.lastIndexOf("COMMIT;")));
                    statement.execute("""
                            INSERT INTO com_corp (tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
                            VALUES (101,1,'A1','test-101-1','Test','test'),
                                   (101,2,'A2','test-101-2','Test','test'),
                                   (102,1,'B1','test-102-1','Test','test');
                            INSERT INTO hrm_person (tenant_id,branch_id,person_key,employee_no,name_ko,created_by)
                            SELECT tenant_id,branch_id,repeat('a',80),'same',corp_name,'test' FROM com_corp;
                            INSERT INTO hrm_person_concurrent
                                (tenant_id,branch_id,concurrent_key,person_key,concurrent_employee_no,concurrent_number,created_by)
                            SELECT tenant_id,branch_id,repeat('b',80),repeat('a',80),'same_1',1,'test' FROM com_corp;
                            INSERT INTO hrm_org_reorg (tenant_id,branch_id,reorg_key,reorg_dt,created_by)
                            SELECT tenant_id,branch_id,repeat('c',80),'2020-01-01','test' FROM com_corp;
                            INSERT INTO hrm_org_dept (tenant_id,branch_id,dept_key,reorg_key,dept_cd,
                                dept_nm,change_type_cd,dept_sys_cd,created_by)
                            SELECT tenant_id,branch_id,repeat('d',80),repeat('c',80),'D1',corp_name,'NEW','D1','test' FROM com_corp;
                            INSERT INTO com_code (tenant_id,branch_id,code,code_name,parent_code,created_by)
                            SELECT tenant_id,branch_id,'000','Root','000','test' FROM com_corp;
                            INSERT INTO com_code (tenant_id,branch_id,code,code_name,parent_code,created_by)
                            SELECT tenant_id,branch_id,v.code,v.code,'000','test'
                            FROM com_corp CROSS JOIN (VALUES ('105-010'),('105-060'),('102-010'),('102-020'),
                                ('101-010'),('101-020')) v(code);
                            INSERT INTO hrm_person (tenant_id,branch_id,person_key,employee_no,name_ko,created_by)
                            VALUES (101,1,repeat('9',80),'only-a1','Only A1','test');
                            INSERT INTO hrm_person_concurrent
                                (tenant_id,branch_id,concurrent_key,person_key,concurrent_employee_no,concurrent_number,created_by)
                            VALUES (101,1,repeat('9',80),repeat('a',80),'same_2',2,'test');
                            INSERT INTO hrm_org_dept (tenant_id,branch_id,dept_key,reorg_key,dept_cd,
                                dept_nm,change_type_cd,dept_sys_cd,created_by)
                            VALUES (101,1,repeat('9',80),repeat('c',80),'D9','Only A1','NEW','D9','test');
                            INSERT INTO com_code (tenant_id,branch_id,code,code_name,parent_code,created_by)
                            VALUES (101,1,'999-010','Only A1','000','test');
                            INSERT INTO sys_country
                                (tenant_id,branch_id,country_code,country_name_ko,country_name_en,flag_emoji,created_by)
                            VALUES (101,1,'ZZ','Only A1','Only A1','ZZ','test');
                            """);
                    var mapper = session.getMapper(ScopedAssignmentMapper.class);
                    var a1 = new TenantScope(101, 1);
                    var a2 = new TenantScope(101, 2);
                    var b1 = new TenantScope(102, 1);
                    for (TenantScope scope : new TenantScope[] { a1, a2, b1 }) {
                        var row = assignment("e", null, 1);
                        assertThat(mapper.setCreate(scope, row, "creator", "127.0.0.1")).isEqualTo(1);
                        assertThat(mapper.setCreate(scope, assignment("f", "b".repeat(80), 1), "creator", null)).isEqualTo(1);
                        var selected = mapper.getInfo(scope, row.getAssignmentKey());
                        assertThat(selected.getNameKo()).isEqualTo(scope.equals(a1) ? "A1" : scope.equals(a2) ? "A2" : "B1");
                        assertThat(selected.getDeptCd()).isEqualTo("D1");
                        assertThat(selected.getDepartmentKey()).isEqualTo("d".repeat(80));
                        assertThat(selected.getVersion()).isZero();
                        assertThat(mapper.selectTargetAssignments(scope, row.getPersonKey(), null)).hasSize(1);
                        assertThat(mapper.selectTargetAssignments(scope, row.getPersonKey(), "b".repeat(80))).hasSize(1);
                    }
                    var row = mapper.getInfo(a1, "e".repeat(80));
                    row.setRemark("Changed");
                    assertThat(mapper.setUpdate(a1, row, "editor", null)).isEqualTo(1);
                    assertThat(mapper.setUpdate(a1, row, "stale", null)).isZero();
                    assertThat(mapper.getInfo(a2, row.getAssignmentKey()).getRemark()).isNull();
                    assertThat(mapper.getInfo(b1, row.getAssignmentKey()).getVersion()).isZero();
                    assertThat(mapper.delRemove(a1, row.getAssignmentKey(), 0, "stale", "editor", null)).isZero();

                    var later = assignment("1", null, 2);
                    later.setAssignmentTypeCode("105-060");
                    later.setGradeCode("102-020");
                    later.setAssignmentEndDate(LocalDate.of(2020, 1, 2));
                    assertThat(mapper.setCreate(a1, later, "creator", null)).isEqualTo(1);
                    var future = assignment("2", null, 1);
                    future.setAssignmentDate(LocalDate.of(2099, 1, 1));
                    assertThat(mapper.setCreate(a1, future, "creator", null)).isEqualTo(1);
                    var due = AssignmentRules.effective(
                            new ArrayList<>(mapper.selectTargetAssignments(a1, row.getPersonKey(), null)),
                            LocalDate.of(2026, 1, 1));
                    assertThat(due.getAssignmentKey()).isEqualTo(later.getAssignmentKey());
                    assertThat(mapper.getInfo(a2, later.getAssignmentKey())).isNull();
                    assertThat(mapper.setUpdate(a2, later, "other", null)).isZero();
                    assertThat(mapper.delRemove(b1, later.getAssignmentKey(), 0, "other", "other", null)).isZero();
                    assertThat(mapper.delRemove(a1, row.getAssignmentKey(), 1, "confirmed", "editor", "127.0.0.2")).isEqualTo(1);
                    assertThat(mapper.getInfo(a1, row.getAssignmentKey())).isNull();
                    assertThat(mapper.getInfo(a2, row.getAssignmentKey())).isNotNull();
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM hrm_person_assignment WHERE tenant_id=101 AND branch_id=1
                                AND assignment_key=repeat('e',80) AND is_deleted AND NOT is_active AND version=2
                                AND created_by='creator' AND created_ip='127.0.0.1'::inet
                                AND deleted_at IS NOT NULL AND deleted_by='editor'
                                AND updated_at IS NOT NULL AND updated_by='editor' AND updated_ip='127.0.0.2'::inet
                            """)) {
                        result.next();
                        assertThat(result.getInt(1)).isEqualTo(1);
                    }
                    for (String change : new String[] {
                            "department_key=repeat('9',80)", "person_key=repeat('9',80)",
                            "concurrent_key=repeat('9',80)", "grade_code='999-010'", "dispatch_country_code='ZZ'" }) {
                        var savepoint = connection.setSavepoint();
                        assertThatThrownBy(() -> statement.execute("UPDATE hrm_person_assignment SET " + change
                                + " WHERE tenant_id=101 AND branch_id=2 AND assignment_key=repeat('e',80)"))
                                .isInstanceOf(SQLException.class).satisfies(error ->
                                        assertThat(((SQLException) error).getSQLState()).isEqualTo("23503"));
                        connection.rollback(savepoint);
                    }

                    var concurrentMapper = session.getMapper(ScopedConcurrentMapper.class);
                    String personKey = "a".repeat(80);
                    String concurrentKey = "b".repeat(80);
                    var today = LocalDate.of(2026, 1, 1);
                    Person employee = concurrentMapper.lockEmployee(a1, personKey);
                    assertThat(employee.getAppliedAssignmentKey()).isNull();
                    assertThat(employee.getEmployeeNo()).isEqualTo("same");
                    assertThat(concurrentMapper.lockEmployee(a2, personKey).getAppliedAssignmentKey()).isNull();
                    assertThat(concurrentMapper.lockEmployee(b1, personKey).getAppliedAssignmentKey()).isNull();
                    assertThat(concurrentMapper.lockConcurrent(a1, personKey, concurrentKey).getAppliedAssignmentKey()).isNull();
                    assertThat(mapper.applyConcurrent(a1, "9".repeat(80), concurrentKey, today, "wrong-owner", null)).isZero();
                    assertThat(mapper.applyConcurrent(a2, personKey, "9".repeat(80), today, "wrong-branch", null)).isZero();
                    assertThat(mapper.applyConcurrent(a1, personKey, concurrentKey, today, "applier", null)).isEqualTo(1);
                    assertThat(mapper.applyConcurrent(a1, personKey, concurrentKey, today, "duplicate", null)).isZero();
                    Person concurrent = concurrentMapper.lockConcurrent(a1, personKey, concurrentKey);
                    assertThat(concurrent.getAppliedAssignmentKey()).isEqualTo("f".repeat(80));
                    assertThat(concurrent.getServiceStatusCode()).isEqualTo("101-010");
                    assertThat(concurrent.getRetireDate()).isNull();
                    assertThat(concurrentMapper.lockEmployee(a1, personKey).getAppliedAssignmentKey()).isNull();

                    var revision = mapper.getInfo(a1, later.getAssignmentKey());
                    revision.setAssignmentTypeCode("105-010");
                    revision.setGradeCode("102-010");
                    assertThat(mapper.setUpdate(a1, revision, "reviser", null)).isEqualTo(1);
                    statement.execute("SET CONSTRAINTS ALL IMMEDIATE");
                    assertThat(concurrentMapper.lockEmployee(a1, personKey).getAppliedAssignmentVersion()).isNull();

                    statement.execute("UPDATE hrm_person SET next_concurrent_number=3, grade_code='102-010' WHERE tenant_id=101 AND branch_id=1");
                    assertThat(concurrentMapper.advanceConcurrentNumber(a1, personKey, 3, "creator", null)).isEqualTo(1);
                    Person newConcurrent = new Person();
                    newConcurrent.setPersonKey(personKey);
                    newConcurrent.setConcurrentKey("7".repeat(80));
                    newConcurrent.setNextConcurrentNumber(3);
                    assertThat(concurrentMapper.insertConcurrent(a1, newConcurrent, "creator", "127.0.0.4")).isEqualTo(1);
                    var selected = concurrentMapper.lockConcurrent(a1, personKey, newConcurrent.getConcurrentKey());
                    assertThat(selected.getAppliedAssignmentKey()).isNull();
                    assertThat(selected.getAppliedAssignmentVersion()).isNull();
                    assertThat(selected.getGradeCode()).isEqualTo("102-010");
                    try (var result = statement.executeQuery("""
                            SELECT count(*) FROM hrm_person_concurrent WHERE tenant_id=101 AND branch_id=1
                                AND concurrent_key=repeat('7',80) AND created_by='creator'
                                AND created_ip='127.0.0.4'::inet AND updated_by IS NULL AND updated_at IS NULL AND updated_ip IS NULL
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

    private static ScopedAssignmentDto assignment(String key, String concurrentKey, int order) {
        var row = new ScopedAssignmentDto();
        row.setAssignmentKey(key.repeat(80));
        row.setPersonKey("a".repeat(80));
        row.setEmployeeNo(concurrentKey == null ? "same" : "same_1");
        row.setConcurrentKey(concurrentKey);
        row.setDepartmentKey("d".repeat(80));
        row.setAssignmentDate(LocalDate.of(2020, 1, 1));
        row.setAssignmentOrder(order);
        row.setAssignmentTypeCode("105-010");
        row.setGradeCode("102-010");
        row.setVersion(0L);
        return row;
    }
}
