package com.main.app.common.scheduler;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class ScopedSchedulerRegistrationDatabaseTest {
    private Connection admin;
    private String database;
    private String url;
    private String user;
    private String password;
    private SqlSession session;
    private ScopedSchedulerRegistrationMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        String baseUrl = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank(), "Requires a disposable cluster with database creation permission");
        user = System.getenv("TENANT_TEST_DB_USER");
        password = System.getenv("TENANT_TEST_DB_PASSWORD");
        admin = DriverManager.getConnection(baseUrl, user, password);
        database = "registration_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE " + database);
        }
        url = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1) + database;
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("scoped-registration-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/scheduler/ScopedSchedulerRegistrationMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        session = new SqlSessionFactoryBuilder().build(configuration).openSession(true);
        mapper = session.getMapper(ScopedSchedulerRegistrationMapper.class);
        try (var connection = DriverManager.getConnection(url, user, password); var statement = connection.createStatement()) {
            statement.execute(Files.readString(Path.of("docs", "table_prerequisites.sql")));
            statement.execute(Files.readString(Path.of("docs", "table", "sys_tenant.sql")));
            statement.execute(Files.readString(Path.of("docs", "table", "sys_branch.sql")));
            statement.execute(Files.readString(Path.of("docs", "table", "sys_scheduler_definition.sql")));
            statement.execute("""
                    INSERT INTO sys_tenant(tenant_id,branch_id,tenant_name,created_by)
                    VALUES (101,1,'A','test'),(102,1,'B','test'),(103,1,'inactive','test');
                    INSERT INTO sys_branch(tenant_id,branch_id,branch_name,created_by)
                    VALUES (101,1,'A1','test'),(101,2,'A2','test'),(102,1,'B1','test'),(103,1,'inactive','test');
                    INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                        business_code,is_enabled,run_on_startup,catchup_enabled,lock_timeout_seconds,created_by)
                    VALUES
                        (101,1,'HRM_ASSIGNMENT_SYNC','A1','0 0 * * * *','Asia/Seoul','HRM_ASSIGNMENT',true,true,false,60,'test'),
                        (101,2,'HRM_ASSIGNMENT_SYNC','A2','0 0/30 * * * *','UTC','HRM_ASSIGNMENT',true,false,true,60,'test'),
                        (102,1,'HRM_ASSIGNMENT_SYNC','B1','0 15 * * * *','Pacific/Auckland','HRM_ASSIGNMENT',false,false,false,60,'test'),
                        (103,1,'HRM_ASSIGNMENT_SYNC','inactive tenant','0 0 * * * *','UTC','HRM_ASSIGNMENT',true,false,false,60,'test');
                    UPDATE sys_tenant SET is_active=false WHERE tenant_id=103;
                    UPDATE sys_branch SET is_active=false WHERE tenant_id=101 AND branch_id=2;
                    UPDATE sys_scheduler_definition SET is_active=false WHERE tenant_id=102;
                    """);
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        if (session != null) session.close();
        if (admin != null) {
            try (var statement = admin.createStatement()) {
                if (database != null) statement.execute("DROP DATABASE " + database);
            } finally {
                admin.close();
            }
        }
    }

    @Test
    void enumeratesOnlyActiveDefinitionsWithinActiveTenantAndBranchScopes() {
        var definitions = mapper.getActiveDefinitions();
        assertThat(definitions).hasSize(1);
        var definition = definitions.getFirst();
        assertThat(definition.scope().tenantId()).isEqualTo(101);
        assertThat(definition.scope().branchId()).isEqualTo(1);
        assertThat(definition.getJobCode()).isEqualTo("HRM_ASSIGNMENT_SYNC");
        assertThat(definition.getZoneId()).isEqualTo("Asia/Seoul");
        assertThat(definition.getEnabled()).isTrue();
        assertThat(definition.getRunOnStartup()).isTrue();
        assertThat(definition.getCatchupEnabled()).isFalse();
    }

    @Test
    void retainsDisabledDefinitionSoReconcilerCanCancelItsScopedRegistration() throws Exception {
        try (var connection = DriverManager.getConnection(url, user, password); var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                        business_code,is_enabled,lock_timeout_seconds,created_by)
                    VALUES (101,1,'OTHER_JOB','disabled','0 0 * * * *','UTC',NULL,false,60,'test');
                    """);
        }
        var definitions = mapper.getActiveDefinitions();
        assertThat(definitions).extracting(ScopedSchedulerDefinition::getJobCode)
                .containsExactly("HRM_ASSIGNMENT_SYNC", "OTHER_JOB");
        assertThat(definitions.getLast().getEnabled()).isFalse();
    }
}
