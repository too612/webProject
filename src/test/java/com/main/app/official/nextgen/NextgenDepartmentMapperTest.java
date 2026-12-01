package com.main.app.official.nextgen;

import com.main.app.common.tenant.TenantScope;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.official.nextgen.dto.NextgenDepartmentDto;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.sql.DriverManager;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NextgenDepartmentMapperTest {
    private static final String RESOURCE = "mapper/official/nextgen/NextgenDepartmentMapper.xml";

    private void loadMapper(Configuration configuration) throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(RESOURCE)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, RESOURCE, configuration.getSqlFragments()).parse();
        }
    }

    @Test
    void pagesSelectTheCorrespondingDepartmentInTheRequestScope() {
        var mapper = mock(NextgenDepartmentMapper.class);
        var tenantDomains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        var school = new NextgenDepartmentDto();
        var youth = new NextgenDepartmentDto();
        when(tenantDomains.requireCurrentScope()).thenReturn(scope);
        when(mapper.selectDepartment(scope, "어린이공동체")).thenReturn(school);
        when(mapper.selectDepartment(scope, "청소년공동체")).thenReturn(youth);
        var service = new NextgenDepartmentService(mapper, tenantDomains);
        assertThat(service.getSchoolDepartment()).isSameAs(school);
        assertThat(service.getYouthDepartment()).isSameAs(youth);
    }

    @Test
    void queryUsesScopedCurrentHierarchyAndDoesNotReturnStudentNames() throws Exception {
        var configuration = new Configuration();
        loadMapper(configuration);
        var sql = configuration.getMappedStatement(NextgenDepartmentMapper.class.getName() + ".selectDepartment")
                .getBoundSql(Map.of("scope", new TenantScope(101, 2), "departmentName", "어린이공동체")).getSql();
        assertThat(sql).contains(
                "child.parent_dept_key = nextgen.dept_key",
                "nextgen.parent_dept_key = community.dept_key",
                "nextgen.reorg_key = community.reorg_key",
                "child.reorg_key = nextgen.reorg_key",
                "person.tenant_id = child.tenant_id AND person.branch_id = child.branch_id",
                "person.dept_cd = child.dept_cd AND NOT person.is_deleted",
                "person.employee_no != child.chef_emp_no",
                "reorg_dt <= CURRENT_DATE AND conf_yn = 'Y' AND use_yn = 'Y' AND NOT is_deleted")
                .doesNotContain("person.name_ko");
    }

    @Test
    void departmentCountsOnlyDirectNonDeletedNonLeaderPeopleInCurrentScope() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("nextgen-test", new JdbcTransactionFactory(), source));
        loadMapper(configuration);
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE hrm_org_reorg (
                                tenant_id bigint, branch_id bigint, reorg_key text, reorg_dt date,
                                conf_yn char(1), use_yn char(1), is_deleted boolean, reg_dtm timestamptz
                            );
                            CREATE TEMP TABLE hrm_org_dept (
                                tenant_id bigint, branch_id bigint, reorg_key text, dept_key text,
                                parent_dept_key text, dept_cd text, dept_nm text, dept_level integer,
                                chef_emp_no text, use_yn char(1), is_deleted boolean
                            );
                            CREATE TEMP TABLE hrm_person (
                                tenant_id bigint, branch_id bigint, employee_no text, name_ko text,
                                dept_cd text, is_deleted boolean
                            );
                            INSERT INTO hrm_org_reorg VALUES
                                (1,1,'current',CURRENT_DATE-1,'Y','Y',false,now()),
                                (1,1,'future',CURRENT_DATE+1,'Y','Y',false,now()),
                                (1,1,'draft',CURRENT_DATE,'N','Y',false,now()),
                                (1,2,'current',CURRENT_DATE-1,'Y','Y',false,now());
                            INSERT INTO hrm_org_dept
                            SELECT tenant, branch, 'current', key, parent, code, name, level, leader, 'Y', false
                            FROM (VALUES (1,1),(1,2)) s(tenant,branch)
                            CROSS JOIN (VALUES
                                ('root',NULL,'root','공동체조직',2,NULL),
                                ('next','root','next','차세대공동체',3,NULL),
                                ('school','next','school','어린이공동체',4,'leader'),
                                ('youth','next','youth','청소년공동체',4,NULL),
                                ('sub','school','sub','하위부서',5,NULL),
                                ('other',NULL,'other','다른조직',2,NULL),
                                ('othernext','other','othernext','차세대공동체',3,NULL),
                                ('otherschool','othernext','otherschool','어린이공동체',4,NULL)
                            ) d(key,parent,code,name,level,leader);
                            INSERT INTO hrm_org_dept
                            SELECT tenant_id, branch_id, 'future', dept_key, parent_dept_key, dept_cd,
                                   dept_nm, dept_level, chef_emp_no, use_yn, is_deleted
                            FROM hrm_org_dept WHERE tenant_id=1 AND branch_id=1;
                            INSERT INTO hrm_person VALUES
                                (1,1,'leader','책임자','school',false),
                                (1,1,'one','학생1','school',false),
                                (1,1,'two','학생2','school',false),
                                (1,1,'deleted','삭제인력','school',true),
                                (1,1,'sub','하위인력','sub',false),
                                (1,1,'youth','청소년','youth',false),
                                (1,2,'one','다른사업장','school',false),
                                (2,1,'one','다른기관','school',false);
                            """);
                    var mapper = session.getMapper(NextgenDepartmentMapper.class);
                    var school = mapper.selectDepartment(new TenantScope(1, 1), "어린이공동체");
                    assertThat(school.getDepartmentName()).isEqualTo("어린이공동체");
                    assertThat(school.getLeaderName()).isEqualTo("책임자");
                    assertThat(school.getStudentCount()).isEqualTo(2);
                    var youth = mapper.selectDepartment(new TenantScope(1, 1), "청소년공동체");
                    assertThat(youth.getLeaderName()).isNull();
                    assertThat(youth.getStudentCount()).isEqualTo(1);
                    assertThat(mapper.selectDepartment(new TenantScope(1, 2), "어린이공동체").getStudentCount()).isEqualTo(1);
                    assertThat(mapper.selectDepartment(new TenantScope(2, 1), "어린이공동체")).isNull();
                    statement.execute("UPDATE hrm_org_dept SET use_yn = 'N' WHERE reorg_key='current' AND dept_key='next' AND branch_id=1");
                    session.clearCache();
                    assertThat(mapper.selectDepartment(new TenantScope(1, 1), "어린이공동체")).isNull();
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
