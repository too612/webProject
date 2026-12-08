package com.main.app.common.auth;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.auth.dto.UserTermsConsentDto;
import com.main.app.common.chatbot.PersonnelMapper;
import com.main.app.common.chatbot.provider.PersonnelProvider;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.training.cellgroup.CellGroupMapper;
import com.main.app.official.training.servicegroup.ServiceGroupMapper;
import com.main.app.official.index.OfficialIndexMapper;
import com.main.app.official.index.OfficialIndexService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountMapperDatabaseTest {
    @Test
    void officialIndexRestrictsPostsAndImagesToTheResolvedScope() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("official-index-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/official/index/OfficialIndexMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE com_post (
                                tenant_id bigint, branch_id bigint, post_id bigint, title text, created_at timestamptz,
                                thumbnail_file_id bigint, content_html text, menu_key text, template_code text,
                                status text, is_deleted boolean, popup_link_url text, popup_start_dt timestamp,
                                popup_end_dt timestamp, popup_dismiss_option text, order_no integer
                            );
                            CREATE TEMP TABLE com_file (
                                tenant_id bigint, branch_id bigint, file_id bigint, pgm_id text,
                                ref_id text, is_deleted boolean, file_usage text
                            );
                            INSERT INTO com_post
                            SELECT tenant, branch, id, label || suffix, now(), 999, '<p>text</p>',
                                   menu, template, 'PUBLISHED', false, NULL, NULL, NULL, 'DAY', 1
                            FROM (VALUES (101,1,' A'),(101,2,' B'),(102,1,' C')) s(tenant,branch,suffix)
                            CROSS JOIN (VALUES
                                (10,'Notice','PINNABLE','PINNABLE'),
                                (20,'Slide','BANNER','SLIDE'),
                                (30,'Popup','BANNER','POPUP'),
                                (40,'Bulletin','SINGLE_IMAGE','SINGLE_IMAGE'),
                                (50,'Gallery','GALLERY','GALLERY')
                            ) p(id,label,menu,template);
                            INSERT INTO com_file VALUES
                                (101,1,100,'post','20',false,'attachment'),
                                (101,1,101,'post','30',false,'attachment'),
                                (101,1,102,'post','50',false,'attachment'),
                                (101,2,1,'post','20',false,'attachment'),
                                (101,2,2,'post','30',false,'attachment'),
                                (101,2,3,'post','50',false,'attachment'),
                                (101,2,999,'post','10',false,'attachment'),
                                (102,1,200,'post','20',false,'attachment'),
                                (102,1,201,'post','30',false,'attachment'),
                                (102,1,202,'post','50',false,'attachment');
                            """);
                    var domains = mock(TenantDomainService.class);
                    var service = new OfficialIndexService(session.getMapper(OfficialIndexMapper.class), domains);
                    when(domains.requireCurrentScope()).thenReturn(new TenantScope(101, 1),
                            new TenantScope(101, 2), new TenantScope(102, 1));
                    var a = service.getInfo();
                    var b = service.getInfo();
                    var c = service.getInfo();
                    assertThat(a.getRecentAnnouncements().getFirst().getTitle()).isEqualTo("Notice A");
                    assertThat(a.getRecentAnnouncements().getFirst().getImageUrl()).isNull();
                    assertThat(a.getSlideBanners().getFirst().getImageUrl()).isEqualTo("100");
                    assertThat(a.getPopupBanners().getFirst().getImageUrl()).isEqualTo("101");
                    assertThat(a.getRecentBulletins().getFirst().getTitle()).isEqualTo("Bulletin A");
                    assertThat(a.getRecentGalleries().getFirst().getImageUrl()).isEqualTo("102");
                    assertThat(b.getRecentAnnouncements().getFirst().getImageUrl()).isEqualTo("999");
                    assertThat(b.getSlideBanners().getFirst().getTitle()).isEqualTo("Slide B");
                    assertThat(b.getSlideBanners().getFirst().getImageUrl()).isEqualTo("1");
                    assertThat(b.getPopupBanners().getFirst().getImageUrl()).isEqualTo("2");
                    assertThat(b.getRecentBulletins().getFirst().getTitle()).isEqualTo("Bulletin B");
                    assertThat(b.getRecentGalleries().getFirst().getImageUrl()).isEqualTo("3");
                    assertThat(c.getRecentAnnouncements().getFirst().getTitle()).isEqualTo("Notice C");
                    assertThat(c.getSlideBanners().getFirst().getImageUrl()).isEqualTo("200");
                    assertThat(c.getPopupBanners().getFirst().getImageUrl()).isEqualTo("201");
                    assertThat(c.getRecentBulletins().getFirst().getTitle()).isEqualTo("Bulletin C");
                    assertThat(c.getRecentGalleries().getFirst().getImageUrl()).isEqualTo("202");
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void serviceGroupQueriesSelectLevelThreeChildrenOfTheMinistryOrganization() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/official/training/servicegroup/ServiceGroupMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String namespace = ServiceGroupMapper.class.getName() + ".";
        var scope = new TenantScope(101, 2);
        var parentQuery = configuration.getMappedStatement(namespace + "selectServiceGroup").getBoundSql(scope);
        assertThat(parentQuery.getSql())
                .contains("parent_dept.dept_level = 2", "parent_dept.dept_nm = '사역국조직'")
                .doesNotContain("D000002");
        var metaObject = configuration.newMetaObject(scope);
        assertThat(parentQuery.getParameterMappings()).allSatisfy(mapping -> {
            assertThat(mapping.getProperty()).isIn("ctxTenantId", "ctxBranchId");
            assertThat(metaObject.getValue(mapping.getProperty())).isIn(101L, 2L);
        });

        var childQuery = configuration.getMappedStatement(namespace + "selectServiceGroups")
                .getBoundSql(java.util.Map.of("tenantId", 101L, "branchId", 2L, "parentDeptCd", "D000024"));
        assertThat(childQuery.getSql()).contains(
                "child.parent_dept_key = parent.dept_key",
                "child.reorg_key = parent.reorg_key",
                "parent.dept_level = 2",
                "parent.dept_nm = '사역국조직'",
                "child.dept_level = 3");
    }

    @Test
    void cellGroupQueriesUseOrganizationCategoriesAndExcludeEntireBranches() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/official/training/cellgroup/CellGroupMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String namespace = CellGroupMapper.class.getName() + ".";
        var parameters = java.util.Map.of("tenantId", 101L, "branchId", 2L);
        for (String id : java.util.List.of("selectCellCategories", "selectCellGroups")) {
            var query = configuration.getMappedStatement(namespace + id).getBoundSql(parameters);
            assertThat(query.getSql()).contains(
                    "organization.dept_level = 2", "organization.dept_nm = '공동체조직'",
                    "category.dept_level = 3", "category.dept_nm NOT IN ('디렉터', '차세대공동체')",
                    "category.parent_dept_key = organization.dept_key",
                    "category.reorg_key = organization.reorg_key",
                    "organization.use_yn = 'Y' AND NOT organization.is_deleted",
                    "category.use_yn = 'Y' AND NOT category.is_deleted",
                    "reorg_dt <= CURRENT_DATE AND conf_yn = 'Y' AND use_yn = 'Y' AND NOT is_deleted")
                    .doesNotContain("D000004", "D000007", "D000021", "parentDeptCd");
            assertThat(query.getParameterMappings()).allSatisfy(mapping -> {
                assertThat(mapping.getProperty()).isIn("tenantId", "branchId");
                assertThat(configuration.newMetaObject(parameters).getValue(mapping.getProperty())).isIn(101L, 2L);
            });
        }
        var cells = configuration.getMappedStatement(namespace + "selectCellGroups").getBoundSql(parameters);
        assertThat(cells.getSql()).contains("JOIN categories parent",
                "child.parent_dept_key = parent.dept_key", "child.reorg_key = parent.reorg_key",
                "child.dept_level = 4", "parent.dept_cd AS category_code", "parent.dept_nm AS category_name",
                "NULL AS meeting_info");
    }

    @Test
    void nestedCommunityQueriesUseTheSameScopeAtEveryLevel() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("community-test", new JdbcTransactionFactory(), source));
        for (String resource : new String[] { "mapper/official/training/servicegroup/ServiceGroupMapper.xml",
                "mapper/official/training/cellgroup/CellGroupMapper.xml" }) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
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
                                chef_emp_no text, use_yn char(1), is_deleted boolean, remark text, sort_order integer
                            );
                            CREATE TEMP TABLE hrm_person (
                                tenant_id bigint, branch_id bigint, employee_no text, name_ko text, dept_cd text,
                                grade_code text, position_code text, service_status_code text, is_deleted boolean,
                                extra_attributes jsonb, ai_profile jsonb
                            );
                            CREATE TEMP TABLE com_code (
                                tenant_id bigint, branch_id bigint, code text, code_name text, parent_code text,
                                use_yn char(1), is_deleted boolean, sort_order integer
                            );
                            INSERT INTO hrm_org_reorg
                            SELECT tenant, branch, 'active', CURRENT_DATE - age, 'Y', 'Y', false, now()
                            FROM (VALUES (101,1,1),(101,2,2),(102,1,3)) s(tenant,branch,age);
                            INSERT INTO hrm_org_reorg VALUES (101,1,'deleted',CURRENT_DATE,'Y','Y',true,now());
                            INSERT INTO hrm_org_dept
                            SELECT tenant, branch, 'active', key, parent, code,
                                   CASE WHEN key IN ('service-root','community-root','cell-category',
                                       'women-category','youth-category','director','nextgen',
                                       'other-category','inactive-category','deleted-category')
                                       THEN name ELSE name || label END, level,
                                   leader, 'Y', false, NULL, 1
                            FROM (VALUES (101,1,' A'),(101,2,' B'),(102,1,' C')) s(tenant,branch,label)
                            CROSS JOIN (VALUES
                                ('service-root',NULL,'D000024','사역국조직',2,'S'),
                                ('service-child','service-root','D000025','Service child',3,'S'),
                                ('service-grandchild','service-child','D000026','Service grandchild',4,NULL),
                                ('service-wrong-level','service-root','D000027','Wrong level',4,NULL),
                                ('legacy-root',NULL,'D000002','Legacy organization',2,NULL),
                                ('legacy-child','legacy-root','D000003','Legacy child',3,NULL),
                                ('community-root',NULL,'COMMUNITY-ROOT','공동체조직',2,NULL),
                                ('cell-category','community-root','MEN-CATEGORY','남성공동체',3,NULL),
                                ('women-category','community-root','WOMEN-CATEGORY','여성공동체',3,NULL),
                                ('youth-category','community-root','YOUTH-CATEGORY','청년공동체',3,NULL),
                                ('cell-child','cell-category','CELL-M','Cell child',4,'C'),
                                ('women-child','women-category','CELL-W','Women cell',4,NULL),
                                ('wrong-cell-level','cell-category','WRONG-LEVEL','Wrong cell level',5,NULL),
                                ('cell-grandchild','cell-child','GRANDCHILD','Grandchild',5,NULL),
                                ('director','community-root','DIRECTOR','디렉터',3,NULL),
                                ('director-child','director','DIRECTOR-CHILD','Director child',4,NULL),
                                ('nextgen','community-root','NEXTGEN','차세대공동체',3,NULL),
                                ('nextgen-child','nextgen','NEXTGEN-CHILD','Nextgen child',4,NULL),
                                ('nextgen-grandchild','nextgen-child','NEXTGEN-GRANDCHILD','Nextgen grandchild',5,NULL),
                                ('other-root',NULL,'OTHER-ROOT','Other organization',2,NULL),
                                ('other-category','other-root','OTHER-CATEGORY','남성공동체',3,NULL),
                                ('other-cell','other-category','OTHER-CELL','Other cell',4,NULL),
                                ('inactive-category','community-root','INACTIVE','Inactive category',3,NULL),
                                ('inactive-child','inactive-category','INACTIVE-CELL','Inactive cell',4,NULL),
                                ('deleted-category','community-root','DELETED','Deleted category',3,NULL),
                                ('deleted-child','deleted-category','DELETED-CELL','Deleted cell',4,NULL)
                            ) d(key,parent,code,name,level,leader);
                            UPDATE hrm_org_dept SET use_yn = 'N' WHERE dept_key = 'inactive-category';
                            UPDATE hrm_org_dept SET is_deleted = true WHERE dept_key = 'deleted-category';
                            INSERT INTO hrm_org_reorg
                            SELECT tenant, branch, revision, CURRENT_DATE + age, confirmed, 'Y', false, now()
                            FROM (VALUES (101,1),(101,2),(102,1)) s(tenant,branch)
                            CROSS JOIN (VALUES ('old',-100,'Y'),('future',1,'Y'),('draft',0,'N')) r(revision,age,confirmed);
                            INSERT INTO hrm_org_dept
                            SELECT tenant_id, branch_id, revision, dept_key, parent_dept_key, dept_cd,
                                   dept_nm, dept_level, chef_emp_no, use_yn, is_deleted, remark, sort_order
                            FROM hrm_org_dept
                            CROSS JOIN (VALUES ('old'),('future'),('draft')) r(revision)
                            WHERE reorg_key = 'active';
                            INSERT INTO hrm_person
                            SELECT tenant, branch, employee, name || label, dept, NULL, '103-010',
                                   '101-010', false, '{}'::jsonb, '{}'::jsonb
                            FROM (VALUES (101,1,' A'),(101,2,' B'),(102,1,' C')) s(tenant,branch,label)
                            CROSS JOIN (VALUES ('S','Service person','D000025'),('C','Cell person','CELL-M'))
                                p(employee,name,dept);
                            INSERT INTO hrm_person VALUES
                                (101,1,'deleted','Deleted person','D000025',NULL,'103-010','101-010',
                                 true,'{}','{}');
                            INSERT INTO com_code
                            SELECT tenant, branch, '103-010', 'Position' || label, '103', 'Y', false, 1
                            FROM (VALUES (101,1,' A'),(101,2,' B'),(102,1,' C')) s(tenant,branch,label);
                            """);
                    var serviceGroups = session.getMapper(ServiceGroupMapper.class);
                    var cellGroups = session.getMapper(CellGroupMapper.class);
                    record Fixture(TenantScope scope, String label) {}
                    for (var entry : java.util.List.of(new Fixture(new TenantScope(101, 1), " A"),
                            new Fixture(new TenantScope(101, 2), " B"),
                            new Fixture(new TenantScope(102, 1), " C"))) {
                        var scope = entry.scope();
                        var label = entry.label();
                        var service = serviceGroups.selectServiceGroup(scope);
                        assertThat(service.getParentDepartmentName()).isEqualTo("사역국조직");
                        assertThat(service.getParentDepartmentDescription()).isEqualTo("사역국조직 소개");
                        assertThat(service.getGroups()).hasSize(1);
                        var serviceChild = service.getGroups().getFirst();
                        assertThat(serviceChild.getDeptCode()).isEqualTo("D000025");
                        assertThat(serviceChild.getTitle()).isEqualTo("Service child" + label);
                        assertThat(serviceChild.getLeaderRole()).isEqualTo("Position" + label);
                        assertThat(serviceChild.getMembers()).hasSize(1);
                        assertThat(serviceChild.getMembers().getFirst().getName()).isEqualTo("Service person" + label);
                        var cells = cellGroups.selectCellGroup(scope);
                        assertThat(cells.getCategories()).extracting("name")
                                .containsExactly("남성공동체", "여성공동체", "청년공동체");
                        assertThat(cells.getCategories()).extracting("code")
                                .containsExactly("MEN-CATEGORY", "WOMEN-CATEGORY", "YOUTH-CATEGORY");
                        assertThat(cells.getGroups()).extracting("deptCode").containsExactly("CELL-M", "CELL-W");
                        var cell = cells.getGroups().getFirst();
                        assertThat(cell.getTitle()).isEqualTo("Cell child" + label);
                        assertThat(cell.getCategoryCode()).isEqualTo("MEN-CATEGORY");
                        assertThat(cell.getCategoryName()).isEqualTo("남성공동체");
                        assertThat(cell.getMeetingInfo()).isNull();
                        assertThat(cell.getMembers()).hasSize(1);
                        assertThat(cell.getMembers().getFirst().getName()).isEqualTo("Cell person" + label);
                    }
                    assertThat(serviceGroups.selectServiceGroup(new TenantScope(999, 1))).isNull();
                    assertThat(cellGroups.selectCellGroup(new TenantScope(999, 1)).getGroups()).isEmpty();
                    assertThat(cellGroups.selectCellGroup(new TenantScope(999, 1)).getCategories()).isEmpty();
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void accountsConsentsAndPermissionsAreScopedToTheSelectedBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("account-test", new JdbcTransactionFactory(), source));
        for (String resource : new String[] { "mapper/common/auth/UserMapper.xml", "mapper/common/auth/PermissionMapper.xml",
                "mapper/common/chatbot/PersonnelMapper.xml" }) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    for (String file : new String[] { "sys_user.sql", "sys_terms_policy.sql", "sys_user_terms_consent.sql",
                            "sys_role.sql", "sys_program.sql", "sys_program_action.sql",
                            "sys_role_program_action.sql", "sys_user_program_action.sql", "sys_user_role.sql" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", file)));
                    }
                    statement.execute("""
                            INSERT INTO sys_terms_policy (tenant_id, branch_id, terms_type, terms_version, title, content,
                                                          effective_from, created_by)
                            VALUES (101,1,'TERMS','v1','A','A content',now(),'test'),
                                   (101,2,'TERMS','v1','B','B content',now(),'test');
                            INSERT INTO sys_terms_policy (tenant_id, branch_id, terms_type, terms_version, title, content,
                                                          effective_from, effective_to, created_by)
                            VALUES (101,1,'TERMS','future','Future','Future',now() + interval '1 day',NULL,'test'),
                                   (101,1,'TERMS','expired','Expired','Expired',now() - interval '2 days',
                                    now() - interval '1 day','test'),
                                   (101,1,'PRIVACY','expired','Expired privacy','Expired privacy',
                                    now() - interval '2 days',now() - interval '1 day','test'),
                                   (101,1,'MARKETING','future','Future marketing','Future marketing',
                                    now() + interval '1 day',NULL,'test');
                            INSERT INTO sys_role (tenant_id, branch_id, role_id, role_name, reg_user)
                            VALUES (101,1,'ROLE','A','test'),(101,2,'ROLE','B','test');
                            INSERT INTO sys_program (tenant_id, branch_id, program_id, program_name, category_code, reg_user)
                            VALUES (101,1,'page','A','test','test'),(101,2,'page','B','test','test');
                            CREATE TEMP TABLE com_corp (
                                tenant_id bigint, branch_id bigint, is_active boolean, is_deleted boolean
                            );
                            INSERT INTO com_corp VALUES (101,1,true,false),(101,2,true,false);
                            INSERT INTO sys_program_action (tenant_id,branch_id,program_id,action_code,action_name,is_active,created_by)
                            VALUES (101,1,'page','READ','Read',true,'test'),(101,2,'page','CREATE','Create',true,'test');
                            INSERT INTO sys_role_program_action
                                (tenant_id,branch_id,role_id,program_id,action_code,is_allowed,created_by)
                            VALUES (101,1,'ROLE','page','READ',true,'test'),
                                   (101,2,'ROLE','page','CREATE',true,'test');
                            """);
                    var users = session.getMapper(UserMapper.class);
                    var permissions = session.getMapper(PermissionMapper.class);
                    var a = new TenantScope(101, 1);
                    var b = new TenantScope(101, 2);
                    UserDto first = user("same", "a@example.test");
                    UserDto second = user("same", "b@example.test");
                    assertThat(users.insertUser(a, first)).isEqualTo(1);
                    assertThat(users.insertUser(b, second)).isEqualTo(1);
                    assertThat(first.getUserSeq()).isNotNull();
                    assertThat(second.getUserSeq()).isNotNull();
                    statement.execute("""
                            CREATE TEMP TABLE hrm_person (
                                tenant_id bigint, branch_id bigint, employee_no varchar(30),
                                grade_code varchar(30), position_code varchar(30), is_deleted boolean,
                                service_status_code varchar(30), extra_attributes jsonb
                            );
                            CREATE TEMP TABLE com_code (
                                tenant_id bigint, branch_id bigint, code varchar(30),
                                code_name varchar(100), parent_code varchar(30),
                                use_yn char(1), is_deleted boolean
                            );
                            UPDATE sys_user SET employee_no = 'EMP', phone = '01012345678'
                            WHERE tenant_id = 101 AND branch_id = 1 AND user_id = 'same';
                            UPDATE sys_user SET employee_no = 'EMP-B'
                            WHERE tenant_id = 101 AND branch_id = 2 AND user_id = 'same';
                            INSERT INTO hrm_person VALUES
                                (101,1,'EMP','102-010','103-010',false,'101-010','{}'),
                                (101,2,'EMP-B','102-010','103-010',false,'101-010','{}'),
                                (101,1,'DELETED',NULL,'103-010',true,'101-010','{}'),
                                (101,1,'RETIRED',NULL,'103-010',false,'101-020','{}'),
                                (101,1,'NO_CODE',NULL,'103-020',false,'101-010','{"role":"Fallback"}'),
                                (102,1,'OTHER',NULL,'103-010',false,'101-010','{}');
                            INSERT INTO com_code VALUES
                                (101,1,'102-010','Grade A','102','Y',false),
                                (101,1,'103-010','Position A','103','Y',false),
                                (101,2,'102-010','Grade B','102','Y',false),
                                (101,2,'103-010','Position B','103','Y',false),
                                (101,1,'103-020','Deleted code','103','Y',true),
                                (102,1,'103-010','Position C','103','Y',false);
                            INSERT INTO sys_user_role (tenant_id,branch_id,user_id,role_id,reg_user)
                            VALUES (101,1,'same','ROLE','test'),(101,2,'same','ROLE','test')
                            """);
                    var current = users.selectCurrentUser(a, "same");
                    assertThat(current.userSeq()).isEqualTo(first.getUserSeq());
                    assertThat(current.userId()).isEqualTo("same");
                    assertThat(current.userName()).isEqualTo("Test");
                    assertThat(current.employeeNo()).isEqualTo("EMP");
                    assertThat(current.phone()).isEqualTo("01012345678");
                    assertThat(current.gradeName()).isEqualTo("Grade A");
                    assertThat(current.positionName()).isEqualTo("Position A");
                    assertThat(users.selectCurrentUser(b, "same").gradeName()).isEqualTo("Grade B");
                    assertThat(users.selectCurrentUser(b, "same").employeeNo()).isEqualTo("EMP-B");
                    assertThat(users.selectCurrentUser(new TenantScope(102, 1), "same")).isNull();
                    var domains = mock(TenantDomainService.class);
                    var personnel = new PersonnelProvider(session.getMapper(PersonnelMapper.class), domains);
                    when(domains.requireCurrentScope()).thenReturn(a, b, new TenantScope(102, 1));
                    assertThat(personnel.resolve("").get("personnel_items"))
                            .contains("Position A: 1명", "Fallback: 1명")
                            .doesNotContain("Position B", "Position C", "Deleted code");
                    assertThat(personnel.resolve("").get("personnel_items"))
                            .contains("Position B: 1명").doesNotContain("Position A", "Fallback");
                    assertThat(personnel.resolve("").get("personnel_items"))
                            .contains("Position C: 1명").doesNotContain("Position A", "Position B");
                    statement.execute("UPDATE sys_user SET employee_no = NULL WHERE tenant_id = 101 AND branch_id = 2");
                    session.clearCache();
                    assertThat(users.selectCurrentUser(b, "same").gradeName()).isNull();
                    assertThat(users.selectCurrentUser(b, "same").employeeNo()).isNull();
                    statement.execute("UPDATE sys_user SET use_yn = 'N' WHERE tenant_id = 101 AND branch_id = 1");
                    session.clearCache();
                    assertThat(users.selectCurrentUser(a, "same")).isNull();
                    statement.execute("UPDATE sys_user SET use_yn = 'Y' WHERE tenant_id = 101 AND branch_id = 1");
                    session.clearCache();
                    var consent = new UserTermsConsentDto();
                    consent.setUserSeq(first.getUserSeq());
                    consent.setTermsType("TERMS");
                    consent.setTermsVersion("v1");
                    consent.setIsRequired(true);
                    consent.setIsAgreed(true);
                    consent.setConsentSource("SIGNUP");
                    assertThat(users.insertUserTermsConsent(a, "same", consent)).isEqualTo(1);
                    try (var rows = statement.executeQuery("SELECT policy_title FROM sys_user_terms_consent")) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(1)).isEqualTo("A");
                    }
                    assertThat(users.selectUserByUserId(a, "same").getEmail()).isEqualTo("a@example.test");
                    assertThat(users.selectUserByUserId(b, "same").getEmail()).isEqualTo("b@example.test");
                    statement.execute("""
                            UPDATE sys_user SET created_at = '2020-01-01 00:00+00', updated_at = '2020-01-02 00:00+00'
                            WHERE tenant_id = 101 AND branch_id = 1 AND user_id = 'same'
                            """);
                    session.clearCache();
                    var datedUser = users.selectUserByUserId(a, "same");
                    assertThat(datedUser.getInsDt()).isEqualTo(
                            OffsetDateTime.parse("2020-01-01T00:00:00Z").atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
                    assertThat(datedUser.getUptDt()).isEqualTo(
                            OffsetDateTime.parse("2020-01-02T00:00:00Z").atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
                    assertThat(users.selectActiveTermsPolicies(a)).extracting("title").containsExactly("A");
                    assertThat(users.selectActiveTermsPolicies(b)).extracting("title").containsExactly("B");
                    assertThat(users.selectActiveTermsVersion(a, "TERMS")).isEqualTo("v1");
                    assertThat(users.selectActiveTermsVersion(a, "PRIVACY")).isNull();
                    assertThat(users.selectActiveTermsVersion(a, "MARKETING")).isNull();
                    statement.execute("""
                            INSERT INTO sys_terms_policy (tenant_id, branch_id, terms_type, terms_version, title, content,
                                                          effective_from, created_by)
                            VALUES (101,1,'MARKETING','v1','Marketing','Marketing content',now(),'test')
                            """);
                    var marketing = new UserTermsConsentDto();
                    marketing.setUserSeq(first.getUserSeq());
                    marketing.setTermsType("MARKETING");
                    marketing.setTermsVersion("v1");
                    marketing.setIsRequired(false);
                    marketing.setIsAgreed(true);
                    marketing.setConsentSource("MYPAGE");
                    assertThat(users.insertUserTermsConsent(a, "same", marketing)).isEqualTo(1);
                    assertThat(users.updateMarketingAgreement(a, "same", true)).isEqualTo(1);
                    assertThat(users.revokeLatestMarketingConsent(a, first.getUserSeq(), "same", "127.0.0.1")).isEqualTo(1);
                    assertThat(users.updateMarketingAgreement(a, "same", false)).isEqualTo(1);
                    session.clearCache();
                    assertThat(users.selectUserByUserId(a, "same").getAgreeMarketing()).isFalse();
                    try (var rows = statement.executeQuery("""
                            SELECT is_agreed, revoked_at IS NOT NULL, updated_by
                            FROM sys_user_terms_consent WHERE terms_type = 'MARKETING'
                            """)) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getBoolean(1)).isTrue();
                        assertThat(rows.getBoolean(2)).isTrue();
                        assertThat(rows.getString(3)).isEqualTo("same");
                    }
                    assertThat(users.insertUserTermsConsent(a, "same", marketing)).isEqualTo(1);
                    assertThat(users.updateMarketingAgreement(a, "same", true)).isEqualTo(1);
                    session.clearCache();
                    assertThat(users.selectUserByUserId(a, "same").getAgreeMarketing()).isTrue();
                    assertThat(users.selectLatestAgreedTerms(a, first.getUserSeq()))
                            .extracting("termsType").containsExactly("MARKETING", "TERMS");
                    assertThat(permissions.selectEffectivePermissionsByUserId(a, "same"))
                            .extracting("actionCode").containsExactly("READ");
                    assertThat(permissions.selectEffectivePermissionsByUserId(b, "same"))
                            .extracting("actionCode").containsExactly("CREATE");
                    users.updateLastLoginDt(a, "same");
                    session.clearCache();
                    assertThat(users.selectUserByUserId(a, "same").getLastLoginDt()).isNotNull();
                    assertThat(users.selectUserByUserId(b, "same").getLastLoginDt()).isNull();
                    OffsetDateTime expires = OffsetDateTime.of(2030, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC);
                    users.lockAccount(a, "same", expires);
                    session.clearCache();
                    assertThat(users.selectUserByUserId(a, "same").getLockExpireDt().toInstant()).isEqualTo(expires.toInstant());
                    assertThat(users.selectUserByUserId(b, "same").getStatus()).isEqualTo("A");
                    users.updateStatus(a, "same", "D");
                    session.clearCache();
                    assertThat(users.selectUserByUserId(a, "same")).isNull();
                    assertThat(users.checkUserIdExists(a, "same")).isEqualTo(1);
                    assertThat(users.selectUserByUserId(b, "same")).isNotNull();
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    private UserDto user(String id, String email) {
        var user = new UserDto();
        user.setUserId(id);
        user.setUserName("Test");
        user.setEmail(email);
        user.setPassword("hash");
        user.setAgreeTerms(true);
        user.setAgreePrivacy(true);
        user.setAgreeMarketing(false);
        return user;
    }
}
