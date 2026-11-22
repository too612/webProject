package com.main.app.common.scheduler;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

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

import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScopedSchedulerPolicyDatabaseTest {
    private static final TenantScope A1 = new TenantScope(101, 1);
    private static final TenantScope A2 = new TenantScope(101, 2);
    private static final TenantScope B1 = new TenantScope(102, 1);
    private static final String JOB = "HRM_ASSIGNMENT_SYNC";
    private static final String BUSINESS = "HRM_ASSIGNMENT";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-17T00:00:00Z");
    private Connection connection;
    private SqlSession session;
    private ScopedSchedulerPolicyMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires an empty, disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var config = new Configuration(new Environment("scoped-policy-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/scheduler/ScopedSchedulerPolicyMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        connection = DriverManager.getConnection(url, user, password);
        connection.setAutoCommit(false);
        session = new SqlSessionFactoryBuilder().build(config).openSession(connection);
        mapper = session.getMapper(ScopedSchedulerPolicyMapper.class);
        execute(Files.readString(Path.of("docs", "table_prerequisites.sql")));
        for (String ddl : new String[] { "com_corp",
                "sys_scheduler_definition", "sys_scheduler_hold", "sys_scheduler_suspension" }) {
            execute(Files.readString(Path.of("docs", "table", ddl + ".sql")));
        }
        execute("""
                INSERT INTO com_corp(tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
                VALUES (101,1,'A1','fixture-101-1','test','test'),
                       (101,2,'A2','fixture-101-2','test','test'),
                       (102,1,'B1','fixture-102-1','test','test');
                """);
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                if (session != null) session.close();
                if (!connection.isClosed()) connection.close();
            }
        }
    }

    @Test
    void automaticAndManualPoliciesKeepHoldPauseAndDisabledSemanticsInsideTheirScope() throws Exception {
        addScopedJobs();
        execute("""
                INSERT INTO sys_scheduler_hold(tenant_id,branch_id,hold_id,business_code,hold_start_at,hold_end_at,reason,created_by)
                VALUES (101,1,7,'HRM_ASSIGNMENT','2026-11-17 00:00+00','2026-11-17 01:00+00','Hold A1','test');
                INSERT INTO sys_scheduler_suspension(tenant_id,branch_id,pause_id,job_code,pause_start_at,pause_end_at,reason,created_by)
                VALUES (101,1,9,NULL,'2026-11-17 00:00+00','2026-11-17 02:00+00','Pause A1','test');
                UPDATE sys_scheduler_definition SET is_enabled=false WHERE tenant_id=101 AND branch_id=1;
                """);
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.BUSINESS_HOLD, JOB);
        assertThat(mapper.evaluate(A1, JOB, NOW).message()).contains("Hold A1");
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW), SchedulerPolicyDecision.BUSINESS_HOLD, BUSINESS);
        for (TenantScope scope : List.of(A2, B1)) {
            assertDecision(mapper.evaluate(scope, JOB, NOW), SchedulerPolicyDecision.ALLOWED, JOB);
            assertDecision(mapper.evaluateBusinessHold(scope, BUSINESS, NOW), SchedulerPolicyDecision.ALLOWED, BUSINESS);
        }
        execute("UPDATE sys_scheduler_hold SET is_active=false");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.PAUSED, JOB);
        assertThat(mapper.evaluate(A1, JOB, NOW).message()).contains("해당 사업장 전체 작업", "Pause A1");
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW), SchedulerPolicyDecision.ALLOWED, BUSINESS);
        execute("UPDATE sys_scheduler_suspension SET is_active=false");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.DISABLED, JOB);
        execute("UPDATE sys_scheduler_definition SET is_enabled=true");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.ALLOWED, JOB);
        execute("""
                UPDATE sys_scheduler_suspension SET is_active=true,job_code='OTHER_JOB';
                """);
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.ALLOWED, JOB);
        assertDecision(mapper.evaluate(A1, "OTHER_JOB", NOW), SchedulerPolicyDecision.PAUSED, "OTHER_JOB");
        execute("UPDATE sys_scheduler_suspension SET job_code='HRM_ASSIGNMENT_SYNC'");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.PAUSED, JOB);
        assertDecision(mapper.evaluate(A1, "OTHER_JOB", NOW), SchedulerPolicyDecision.ALLOWED, "OTHER_JOB");
    }

    @Test
    void rangesAreStartInclusiveEndExclusiveAndInactiveDeletedOrAbsentScopesNeverAuthorize() throws Exception {
        addScopedJobs();
        execute("""
                INSERT INTO sys_scheduler_hold(tenant_id,branch_id,hold_id,business_code,hold_start_at,hold_end_at,created_by)
                VALUES (101,1,7,'HRM_ASSIGNMENT','2026-11-17 00:00+00','2026-11-17 01:00+00','test');
                INSERT INTO sys_scheduler_suspension(tenant_id,branch_id,pause_id,job_code,pause_start_at,pause_end_at,created_by)
                VALUES (101,1,9,NULL,'2026-11-17 00:00+00','2026-11-17 01:00+00','test');
                """);
        assertDecision(mapper.evaluate(A1, JOB, NOW.minusNanos(1000)), SchedulerPolicyDecision.ALLOWED, JOB);
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW.minusNanos(1000)), SchedulerPolicyDecision.ALLOWED, BUSINESS);
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW), SchedulerPolicyDecision.BUSINESS_HOLD, BUSINESS);
        assertDecision(mapper.evaluate(A1, JOB, NOW.plusHours(1)), SchedulerPolicyDecision.ALLOWED, JOB);
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW.plusHours(1)), SchedulerPolicyDecision.ALLOWED, BUSINESS);
        execute("UPDATE sys_scheduler_hold SET is_active=false,is_deleted=true,deleted_by='test',deleted_at=now()");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.PAUSED, JOB);
        assertDecision(mapper.evaluate(A1, JOB, NOW.plusHours(1).minusNanos(1000)), SchedulerPolicyDecision.PAUSED, JOB);
        execute("UPDATE sys_scheduler_suspension SET is_active=false,is_deleted=true,deleted_by='test',deleted_at=now()");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.ALLOWED, JOB);
        execute("UPDATE sys_scheduler_definition SET is_active=false WHERE tenant_id=101 AND branch_id=1");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, JOB);
        assertDecision(mapper.evaluateBusinessHold(A1, BUSINESS, NOW), SchedulerPolicyDecision.ALLOWED, BUSINESS);
        execute("UPDATE sys_scheduler_definition SET is_deleted=true,deleted_by='test',deleted_at=now() WHERE tenant_id=101 AND branch_id=1");
        assertDecision(mapper.evaluate(A1, JOB, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, JOB);
        execute("""
                UPDATE com_corp SET is_active=false WHERE (tenant_id,branch_id) IN ((101,2),(102,1));
                """);
        for (TenantScope scope : List.of(A2, B1, new TenantScope(999, 1), new TenantScope(101, 999))) {
            assertDecision(mapper.evaluate(scope, JOB, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, JOB);
            assertDecision(mapper.evaluateBusinessHold(scope, BUSINESS, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, BUSINESS);
        }
        execute("""
                UPDATE com_corp SET is_deleted=true,deleted_by='test',deleted_at=now()
                WHERE (tenant_id,branch_id) IN ((101,2),(102,1));
                """);
        for (TenantScope scope : List.of(A2, B1)) {
            assertDecision(mapper.evaluate(scope, JOB, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, JOB);
            assertDecision(mapper.evaluateBusinessHold(scope, BUSINESS, NOW), SchedulerPolicyDecision.NOT_CONFIGURED, BUSINESS);
        }
        assertDecision(mapper.evaluate(A1, "UNKNOWN_JOB", NOW), SchedulerPolicyDecision.NOT_CONFIGURED, "UNKNOWN_JOB");
        assertDecision(mapper.evaluateBusinessHold(A1, "OTHER_BUSINESS", NOW), SchedulerPolicyDecision.ALLOWED, "OTHER_BUSINESS");
    }

    @Test
    void suspensionForeignKeysRejectCrossBranchJobsAndUnknownBranches() throws Exception {
        addScopedJobs();
        for (String scope : List.of("101,2", "102,1", "999,1", "101,999")) {
            var savepoint = connection.setSavepoint();
            assertThatThrownBy(() -> execute("""
                    INSERT INTO sys_scheduler_suspension(tenant_id,branch_id,pause_id,job_code,pause_start_at,pause_end_at,created_by)
                    VALUES (%s,9,'OTHER_JOB','2026-11-17 00:00+00','2026-11-17 01:00+00','test')
                    """.formatted(scope))).isInstanceOf(SQLException.class).satisfies(error ->
                            assertThat(((SQLException) error).getSQLState()).isEqualTo("23503"));
            connection.rollback(savepoint);
        }
    }

    private void addScopedJobs() throws SQLException {
        execute("""
                INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                    business_code,is_enabled,lock_timeout_seconds,created_by)
                SELECT tenant_id,branch_id,'HRM_ASSIGNMENT_SYNC','Synthetic','0 0 * * * *','Asia/Seoul',
                    'HRM_ASSIGNMENT',true,1800,'test' FROM com_corp;
                INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                    is_enabled,lock_timeout_seconds,created_by)
                VALUES (101,1,'OTHER_JOB','Synthetic','0 0 * * * *','UTC',true,60,'test');
                """);
    }

    private static void assertDecision(SchedulerPolicyDecision decision, String reason, String subject) {
        assertThat(decision.jobCode()).isEqualTo(subject);
        assertThat(decision.reasonCode()).isEqualTo(reason);
        assertThat(decision.allowed()).isEqualTo(reason.equals(SchedulerPolicyDecision.ALLOWED));
    }

    private void execute(String sql) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
