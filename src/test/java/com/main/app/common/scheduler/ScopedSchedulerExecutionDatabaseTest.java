package com.main.app.common.scheduler;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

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

import com.main.app.common.scheduler.dto.SchedulerHistoryDto;
import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScopedSchedulerExecutionDatabaseTest {
    private static final TenantScope A1 = new TenantScope(101, 1);
    private static final TenantScope A2 = new TenantScope(101, 2);
    private static final TenantScope B1 = new TenantScope(102, 1);
    private static final String JOB = "HRM_ASSIGNMENT_SYNC";
    private Connection connection;
    private SqlSession session;
    private ScopedSchedulerExecutionMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires an empty, disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var config = new Configuration(new Environment("scoped-execution-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/scheduler/ScopedSchedulerExecutionMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        connection = DriverManager.getConnection(url, user, password);
        connection.setAutoCommit(false);
        session = new SqlSessionFactoryBuilder().build(config).openSession(connection);
        mapper = session.getMapper(ScopedSchedulerExecutionMapper.class);
        for (String ddl : new String[] { "sys_tenant", "sys_branch", "sys_branch_domain",
                "sys_scheduler_definition", "sys_scheduler_execution" }) {
            execute(Files.readString(Path.of("docs", "table", ddl + ".sql")));
        }
        execute("""
                INSERT INTO sys_tenant(tenant_id,branch_id,tenant_name,created_by) VALUES (101,1,'A','test'),(102,1,'B','test');
                INSERT INTO sys_branch(tenant_id,branch_id,branch_name,created_by)
                VALUES (101,1,'A1','test'),(101,2,'A2','test'),(102,1,'B1','test');
                INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                    business_code,is_enabled,lock_timeout_seconds,created_by,created_at)
                SELECT tenant_id,branch_id,'HRM_ASSIGNMENT_SYNC','Synthetic','0 0 * * * *','Asia/Seoul',
                    'HRM_ASSIGNMENT',true,60,'original','2020-01-01 00:00+00' FROM sys_branch;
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
    void runHistoryAndJobStateAreAtomicScopedAndCannotBeOverwrittenAfterCompletion() throws Exception {
        var run = ScopedSchedulerRun.create(A1, JOB);
        var row = history();
        assertThat(mapper.setStarted(run, row, "worker")).isZero();
        assertThat(mapper.setAcquireLock(run, "worker")).isEqualTo(1);
        assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(A1, JOB), "other")).isZero();
        assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(A2, JOB), "other")).isEqualTo(1);
        assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(B1, JOB), "other")).isEqualTo(1);
        assertThat(mapper.setStarted(run, row, "worker")).isEqualTo(1);
        assertThat(row.getHistoryId()).isNotNull();
        row.setErrorMessage("Not actually abandoned");
        assertThat(mapper.setAbandoned(run, row, "worker")).isZero();
        var created = mapper.getInfo(A1, row.getHistoryId());
        assertThat(created.getStatus()).isEqualTo("RUNNING");
        assertThat(created.getFinishedAt()).isNull();
        assertThat(created.getTriggerType()).isEqualTo("SCHEDULED");
        assertThat(created.getInstanceId()).isEqualTo("same-instance");
        assertThat(mapper.getInfo(A2, row.getHistoryId())).isNull();
        assertThat(mapper.getInfo(B1, row.getHistoryId())).isNull();
        row.setStatus("SUCCESS");
        row.setProcessedCount(5);
        row.setMessage("Applied");
        for (TenantScope scope : new TenantScope[] { A2, B1 }) {
            var other = new ScopedSchedulerRun(scope, JOB, run.token());
            assertThat(mapper.setRenewLock(other, "wrong-scope")).isZero();
            assertThat(mapper.setReleaseLock(other, "wrong-scope")).isZero();
            assertThat(mapper.setFinished(other, row, "wrong-scope")).isZero();
        }
        assertThat(mapper.setRenewLock(run, "heartbeat")).isEqualTo(1);
        assertThat(mapper.setFinished(run, row, "finisher")).isEqualTo(1);
        var completed = mapper.getInfo(A1, row.getHistoryId());
        assertThat(completed.getStatus()).isEqualTo("SUCCESS");
        assertThat(completed.getProcessedCount()).isEqualTo(5);
        assertThat(completed.getMessage()).isEqualTo("Applied");
        assertThat(completed.getStartedAt()).isEqualTo(created.getStartedAt());
        assertThat(completed.getFinishedAt()).isAfterOrEqualTo(created.getStartedAt());
        assertThat(completed.getDurationMs()).isNotNegative();
        row.setStatus("FAILED");
        row.setMessage("Stale completion");
        assertThat(mapper.setFinished(run, row, "stale")).isZero();
        assertThat(mapper.getInfo(A1, row.getHistoryId()).getStatus()).isEqualTo("SUCCESS");
        assertThat(mapper.setReleaseLock(run, "release")).isEqualTo(1);
        assertThat(mapper.setAcquireLock(run, "replay")).isZero();
        assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(A1, JOB), "new-run")).isEqualTo(1);
        try (var statement = connection.createStatement(); var result = statement.executeQuery("""
                SELECT e.created_by,e.updated_by,e.created_ip,e.updated_ip,
                    j.created_by,j.created_at='2020-01-01 00:00+00'::timestamptz,
                    j.last_status,j.last_message,j.last_success_at=e.finished_at
                FROM sys_scheduler_execution e JOIN sys_scheduler_definition j USING(tenant_id,branch_id,job_code)
                WHERE e.tenant_id=101 AND e.branch_id=1
                """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString(1)).isEqualTo("worker");
            assertThat(result.getString(2)).isEqualTo("finisher");
            assertThat(result.getObject(3)).isNull();
            assertThat(result.getObject(4)).isNull();
            assertThat(result.getString(5)).isEqualTo("original");
            assertThat(result.getBoolean(6)).isTrue();
            assertThat(result.getString(7)).isEqualTo("SUCCESS");
            assertThat(result.getString(8)).isEqualTo("Applied");
            assertThat(result.getBoolean(9)).isTrue();
        }
    }

    @Test
    void expiredLeaseCannotRenewStartFinishOrOverwriteNewOwnerEvenInLongTransaction() throws Exception {
        var expired = ScopedSchedulerRun.create(A1, JOB);
        var row = history();
        assertThat(mapper.setAcquireLock(expired, "worker")).isEqualTo(1);
        assertThat(mapper.setStarted(expired, row, "worker")).isEqualTo(1);
        execute("""
                UPDATE sys_scheduler_definition SET lock_until=clock_timestamp()-interval '1 microsecond'
                WHERE tenant_id=101 AND branch_id=1
                """);
        row.setStatus("SUCCESS");
        row.setProcessedCount(3);
        assertThat(mapper.setRenewLock(expired, "stale")).isZero();
        assertThat(mapper.setStarted(expired, history(), "stale")).isZero();
        assertThat(mapper.setFinished(expired, row, "stale")).isZero();
        var current = ScopedSchedulerRun.create(A1, JOB);
        assertThat(mapper.setAcquireLock(current, "new")).isEqualTo(1);
        assertThat(mapper.setRenewLock(expired, "stale")).isZero();
        assertThat(mapper.setReleaseLock(expired, "stale")).isZero();
        assertThat(mapper.setFinished(expired, row, "stale")).isZero();
        assertThat(mapper.setFinished(current, row, "wrong-history")).isZero();
        assertThat(mapper.setStarted(current, history(), "new")).isEqualTo(1);
        assertThat(mapper.getInfo(A1, row.getHistoryId()).getStatus()).isEqualTo("RUNNING");
        row.setErrorMessage("Expired run");
        assertThat(mapper.setAbandoned(current, row, "wrong-run")).isZero();
        assertThat(mapper.setAbandoned(new ScopedSchedulerRun(A2, JOB, expired.token()), row, "wrong-scope")).isZero();
        assertThat(mapper.setAbandoned(expired, row, "expired-worker")).isEqualTo(1);
        assertThat(mapper.setAbandoned(expired, row, "duplicate")).isZero();
        assertThat(mapper.getInfo(A1, row.getHistoryId()).getStatus()).isEqualTo("FAILED");
        assertThat(mapper.setRenewLock(current, "new")).isEqualTo(1);
        assertThat(mapper.setReleaseLock(current, "new")).isEqualTo(1);
    }

    @Test
    void historyFailureRollsBackJobStateAndFailureDoesNotErasePreviousSuccess() throws Exception {
        var run = ScopedSchedulerRun.create(A1, JOB);
        assertThat(mapper.setAcquireLock(run, "worker")).isEqualTo(1);
        var invalid = history();
        invalid.setInstanceId("");
        var start = connection.setSavepoint();
        assertThatThrownBy(() -> mapper.setStarted(run, invalid, "worker")).hasRootCauseInstanceOf(SQLException.class);
        connection.rollback(start);
        assertThat(jobStatus()).isNull();
        var row = history();
        assertThat(mapper.setStarted(run, row, "worker")).isEqualTo(1);
        row.setStatus("SUCCESS");
        row.setProcessedCount(-1);
        var finish = connection.setSavepoint();
        assertThatThrownBy(() -> mapper.setFinished(run, row, "worker")).hasRootCauseInstanceOf(SQLException.class);
        connection.rollback(finish);
        assertThat(jobStatus()).isEqualTo("RUNNING");
        assertThat(mapper.getInfo(A1, row.getHistoryId()).getStatus()).isEqualTo("RUNNING");
        row.setProcessedCount(1);
        assertThat(mapper.setFinished(run, row, "worker")).isEqualTo(1);
        assertThat(mapper.setReleaseLock(run, "worker")).isEqualTo(1);
        var next = ScopedSchedulerRun.create(A1, JOB);
        var failed = history();
        assertThat(mapper.setAcquireLock(next, "worker")).isEqualTo(1);
        assertThat(mapper.setStarted(next, failed, "worker")).isEqualTo(1);
        failed.setStatus("FAILED");
        failed.setErrorMessage("Synthetic failure");
        failed.setProcessedCount(0);
        assertThat(mapper.setFinished(next, failed, "worker")).isEqualTo(1);
        try (var statement = connection.createStatement(); var result = statement.executeQuery("""
                SELECT j.last_success_at=e.finished_at FROM sys_scheduler_definition j
                JOIN sys_scheduler_execution e USING(tenant_id,branch_id,job_code)
                WHERE j.tenant_id=101 AND j.branch_id=1 AND e.status='SUCCESS'
                """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getBoolean(1)).isTrue();
        }
    }

    @Test
    void inactiveDeletedOrMissingScopeCannotAcquireOrRenewButOwnerCanRelease() throws Exception {
        var run = ScopedSchedulerRun.create(A2, JOB);
        assertThat(mapper.setAcquireLock(run, "worker")).isEqualTo(1);
        execute("UPDATE sys_branch SET is_active=false WHERE tenant_id=101 AND branch_id=2");
        assertThat(mapper.setRenewLock(run, "worker")).isZero();
        assertThat(mapper.setStarted(run, history(), "worker")).isZero();
        assertThat(mapper.setReleaseLock(run, "worker")).isEqualTo(1);
        execute("UPDATE sys_tenant SET is_active=false WHERE tenant_id=102");
        for (TenantScope scope : new TenantScope[] { A2, B1, new TenantScope(101, 999), new TenantScope(999, 1) }) {
            assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(scope, JOB), "worker")).isZero();
        }
        execute("UPDATE sys_scheduler_definition SET is_active=false,is_deleted=true,deleted_by='test',deleted_at=now() WHERE tenant_id=101 AND branch_id=1");
        assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(A1, JOB), "worker")).isZero();
    }

    @Test
    void executionForeignKeyRequiresAJobInItsOwnBranchAndTenant() throws Exception {
        execute("""
                INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                    lock_timeout_seconds,created_by)
                VALUES (101,1,'ONLY_A1','Synthetic','0 0 * * * *','UTC',60,'test')
                """);
        for (String scope : new String[] { "101,2", "102,1", "101,999", "999,1" }) {
            var savepoint = connection.setSavepoint();
            assertThatThrownBy(() -> execute("""
                    INSERT INTO sys_scheduler_execution(tenant_id,branch_id,job_code,run_token,trigger_type,status,
                        started_at,instance_id,created_by)
                    VALUES (%s,'ONLY_A1','00000000-0000-0000-0000-000000000001','SCHEDULED','RUNNING',
                        now(),'test','test')
                    """.formatted(scope))).isInstanceOf(SQLException.class).satisfies(error ->
                            assertThat(((SQLException) error).getSQLState()).isEqualTo("23503"));
            connection.rollback(savepoint);
        }
    }

    private static SchedulerHistoryDto history() {
        var row = new SchedulerHistoryDto();
        row.setTriggerType("SCHEDULED");
        row.setInstanceId("same-instance");
        return row;
    }

    private String jobStatus() throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(
                "SELECT last_status FROM sys_scheduler_definition WHERE tenant_id=101 AND branch_id=1")) {
            result.next();
            return result.getString(1);
        }
    }

    private void execute(String sql) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
