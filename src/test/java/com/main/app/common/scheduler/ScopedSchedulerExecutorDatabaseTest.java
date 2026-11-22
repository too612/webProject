package com.main.app.common.scheduler;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.main.app.common.scheduler.dto.SchedulerHistoryDto;
import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScopedSchedulerExecutorDatabaseTest {
    private static final TenantScope A1 = new TenantScope(101, 1);
    private static final String CODE = "HRM_ASSIGNMENT_SYNC";
    private Connection admin;
    private String database;
    private String url;
    private String user;
    private String password;
    private JdbcTemplate jdbc;
    private TransactionTemplate business;
    private ScopedSchedulerExecutionMapper mapper;
    private ScopedSchedulerExecutor executor;
    private final AtomicReference<Runnable> beat = new AtomicReference<>();

    @BeforeEach
    void setUp() throws Exception {
        String baseUrl = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank(), "Requires a disposable cluster with database creation permission");
        user = System.getenv("TENANT_TEST_DB_USER");
        password = System.getenv("TENANT_TEST_DB_PASSWORD");
        admin = DriverManager.getConnection(baseUrl, user, password);
        database = "executor_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE " + database);
        }
        url = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1) + database;
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        jdbc = new JdbcTemplate(source);
        var config = new Configuration(new Environment("scoped-executor-test", new SpringManagedTransactionFactory(), source));
        for (String resource : new String[] { "mapper/common/scheduler/ScopedSchedulerExecutionMapper.xml",
                "mapper/common/scheduler/ScopedSchedulerPolicyMapper.xml" }) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        var session = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config));
        mapper = session.getMapper(ScopedSchedulerExecutionMapper.class);
        var policy = new ScopedSchedulerPolicyService(session.getMapper(ScopedSchedulerPolicyMapper.class));
        var transactions = new DataSourceTransactionManager(source);
        business = new TransactionTemplate(transactions);
        for (String ddl : new String[] { "sys_tenant", "sys_branch", "sys_scheduler_definition",
                "sys_scheduler_hold", "sys_scheduler_suspension", "sys_scheduler_execution" }) {
            jdbc.execute(Files.readString(Path.of("docs", "table", ddl + ".sql")));
        }
        business.executeWithoutResult(status -> jdbc.execute("""
                INSERT INTO sys_tenant(tenant_id,branch_id,tenant_name,created_by) VALUES (101,1,'A','test'),(102,1,'B','test');
                INSERT INTO sys_branch(tenant_id,branch_id,branch_name,created_by)
                VALUES (101,1,'A1','test'),(101,2,'A2','test'),(102,1,'B1','test');
                INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                    business_code,is_enabled,lock_timeout_seconds,created_by)
                SELECT tenant_id,branch_id,'HRM_ASSIGNMENT_SYNC','Synthetic','0 0 * * * *','Asia/Seoul',
                    'HRM_ASSIGNMENT',true,60,'original' FROM sys_branch;
                """));
        var scheduler = mock(ScheduledExecutorService.class);
        ScheduledFuture<?> future = mock(ScheduledFuture.class);
        doAnswer(call -> {
            beat.set(call.getArgument(0));
            return future;
        }).when(scheduler).scheduleWithFixedDelay(any(), anyLong(), anyLong(), any());
        executor = new ScopedSchedulerExecutor(mapper, policy, transactions, "integration-instance", scheduler);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (executor != null) executor.close();
        if (admin != null) {
            try (var statement = admin.createStatement()) {
                if (database != null) statement.execute("DROP DATABASE " + database);
            } finally {
                admin.close();
            }
        }
    }

    @Test
    void successfulRunCommitsOnlyItsBranchAndPersistsActorAndLifecycle() {
        var result = run(context -> {
            business.executeWithoutResult(status -> {
                context.guardCurrentTransaction();
                jdbc.update("UPDATE sys_branch SET branch_name='Applied A1' WHERE tenant_id=101 AND branch_id=1");
            });
            beat.get().run();
            return SchedulerJobResult.of(1, "Applied A1");
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
        assertThat(jdbc.queryForObject("SELECT branch_name FROM sys_branch WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo("Applied A1");
        assertThat(jdbc.queryForObject("SELECT branch_name FROM sys_branch WHERE tenant_id=101 AND branch_id=2", String.class))
                .isEqualTo("A2");
        assertThat(mapper.getInfo(new TenantScope(102, 1), result.execution().historyId())).isNull();
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM sys_scheduler_execution e JOIN sys_scheduler_definition j USING(tenant_id,branch_id,job_code)
                WHERE e.status='SUCCESS' AND e.created_by='verified-worker' AND e.updated_by='verified-worker'
                    AND e.created_ip IS NULL AND e.updated_ip IS NULL AND j.lock_owner IS NULL AND j.last_status='SUCCESS'
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void leaseExpiryImmediatelyBeforeCommitRollsBackBusinessAndConfirmsOnlyItsFailureHistory() {
        var result = run(context -> {
            business.executeWithoutResult(status -> {
                context.guardCurrentTransaction();
                jdbc.update("UPDATE sys_branch SET branch_name='Must rollback' WHERE tenant_id=101 AND branch_id=1");
                expireFromAnotherConnection();
            });
            fail("Expired lease transaction committed");
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(jdbc.queryForObject("SELECT branch_name FROM sys_branch WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo("A1");
        var history = mapper.getInfo(A1, result.execution().historyId());
        assertThat(history.getStatus()).isEqualTo("FAILED");
        assertThat(history.getErrorMessage()).contains("lease");
    }

    @Test
    void oldExecutionFailureDoesNotOverwriteTheReplacementRun() {
        var replacement = ScopedSchedulerRun.create(A1, CODE);
        var replacementHistory = new SchedulerHistoryDto();
        replacementHistory.setTriggerType("MANUAL");
        replacementHistory.setInstanceId("replacement");
        var result = run(context -> {
            expireFromAnotherConnection();
            assertThat(mapper.setAcquireLock(replacement, "replacement-actor")).isEqualTo(1);
            assertThat(mapper.setStarted(replacement, replacementHistory, "replacement-actor")).isEqualTo(1);
            return SchedulerJobResult.of(10, "Stale result");
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(mapper.getInfo(A1, result.execution().historyId()).getStatus()).isEqualTo("FAILED");
        assertThat(mapper.getInfo(A1, replacementHistory.getHistoryId()).getStatus()).isEqualTo("RUNNING");
        assertThat(jdbc.queryForObject("SELECT lock_owner FROM sys_scheduler_definition WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo(replacement.token());
        assertThat(jdbc.queryForObject("SELECT last_status FROM sys_scheduler_definition WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo("RUNNING");
    }

    @Test
    void policyDisabledBeforeCommitRollsBackBusinessEvenWithALiveLease() {
        var result = run(context -> {
            business.executeWithoutResult(status -> {
                context.guardCurrentTransaction();
                jdbc.update("UPDATE sys_branch SET branch_name='Must rollback' WHERE tenant_id=101 AND branch_id=1");
                executeFromAnotherConnection("UPDATE sys_scheduler_definition SET is_enabled=false WHERE tenant_id=101 AND branch_id=1");
            });
            fail("Disabled policy transaction committed");
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(jdbc.queryForObject("SELECT branch_name FROM sys_branch WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo("A1");
        assertThat(mapper.getInfo(A1, result.execution().historyId()).getStatus()).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT last_status FROM sys_scheduler_definition WHERE tenant_id=101 AND branch_id=1", String.class))
                .isEqualTo("FAILED");
    }

    @Test
    void leaseAndMetadataRechecksDoNotReuseTransactionLocalCacheOrCrossBranches() {
        var acquired = ScopedSchedulerRun.create(A1, CODE);
        assertThat(mapper.setAcquireLock(acquired, "cache-test")).isEqualTo(1);
        business.executeWithoutResult(status -> {
            assertThat(mapper.isLeaseHeld(acquired)).isTrue();
            expireFromAnotherConnection();
            assertThat(mapper.isLeaseHeld(acquired)).isFalse();
            assertThat(mapper.getJobInfo(A1, CODE).getJobName()).isEqualTo("Synthetic");
            executeFromAnotherConnection("UPDATE sys_scheduler_definition SET is_active=false WHERE tenant_id=101 AND branch_id=1");
            assertThat(mapper.getJobInfo(A1, CODE)).isNull();
            assertThat(mapper.getJobInfo(new TenantScope(101, 2), CODE).getJobName()).isEqualTo("Synthetic");
            assertThat(mapper.getJobInfo(new TenantScope(102, 1), CODE).getJobName()).isEqualTo("Synthetic");
            assertThat(mapper.getJobInfo(new TenantScope(999, 1), CODE)).isNull();
        });
        assertThat(mapper.setReleaseLock(acquired, "cache-test")).isEqualTo(1);
    }

    @Test
    void abandonedHistoryCheckSerializesWithAConcurrentLeaseRenewal() throws Exception {
        var run = ScopedSchedulerRun.create(A1, CODE);
        var history = new SchedulerHistoryDto();
        history.setTriggerType("SCHEDULED");
        history.setInstanceId("race-test");
        history.setErrorMessage("Suspected abandoned execution");
        business.executeWithoutResult(status -> {
            assertThat(mapper.setAcquireLock(run, "worker")).isEqualTo(1);
            assertThat(mapper.setStarted(run, history, "worker")).isEqualTo(1);
        });
        jdbc.update("""
                UPDATE sys_scheduler_definition SET lock_until=clock_timestamp()+interval '1 second'
                WHERE tenant_id=101 AND branch_id=1
                """);

        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch heartbeatUpdated = new CountDownLatch(1);
        CountDownLatch allowHeartbeatCommit = new CountDownLatch(1);
        CountDownLatch recoveryStatementStarted = new CountDownLatch(1);
        try {
            var heartbeat = workers.submit(() -> business.execute(status -> {
                int changed = mapper.setRenewLock(run, "worker");
                heartbeatUpdated.countDown();
                await(allowHeartbeatCommit);
                return changed;
            }));
            assertThat(heartbeatUpdated.await(5, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(1200);
            var recovery = workers.submit(() -> business.execute(status -> {
                jdbc.execute("SET LOCAL application_name='tenant-abandoned-recovery-test'");
                recoveryStatementStarted.countDown();
                return mapper.setAbandoned(run, history, "reconciler");
            }));
            assertThat(recoveryStatementStarted.await(5, TimeUnit.SECONDS)).isTrue();
            awaitLockWait("tenant-abandoned-recovery-test");
            assertThat(recovery.isDone()).isFalse();

            allowHeartbeatCommit.countDown();
            assertThat(heartbeat.get(5, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(recovery.get(5, TimeUnit.SECONDS)).isZero();
            assertThat(mapper.getInfo(A1, history.getHistoryId()).getStatus()).isEqualTo("RUNNING");
        } finally {
            allowHeartbeatCommit.countDown();
            workers.shutdownNow();
            assertThat(workers.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void heartbeatOnAnotherThreadInterruptsWorkerButDoesNotLeaveInterruptOnTheCaller() {
        var result = run(context -> {
            expireFromAnotherConnection();
            var thread = Thread.ofPlatform().start(beat.get());
            try {
                thread.join(5000);
            } catch (InterruptedException expected) {
                // Heartbeat deliberately interrupts this worker after detecting lease loss.
            }
            return SchedulerJobResult.of(1, "Ignored interruption");
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
        assertThat(mapper.getInfo(A1, result.execution().historyId()).getStatus()).isEqualTo("FAILED");
    }

    private void expireFromAnotherConnection() {
        executeFromAnotherConnection("UPDATE sys_scheduler_definition SET lock_until=clock_timestamp()-interval '1 second' WHERE tenant_id=101 AND branch_id=1");
    }

    private void executeFromAnotherConnection(String sql) {
        try (var connection = DriverManager.getConnection(url, user, password); var statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (java.sql.SQLException failure) {
            throw new IllegalStateException("Independent test change failed", failure);
        }
    }

    private void awaitLockWait(String applicationName) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Integer waiting = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE application_name=? AND wait_event_type='Lock'
                    """, Integer.class, applicationName);
            if (waiting != null && waiting > 0) return;
            Thread.sleep(10);
        }
        fail("Abandonment did not wait for the lease owner row lock");
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for test release");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for test release", interrupted);
        }
    }

    private ScopedSchedulerExecutor.Result run(ScopedSchedulerExecutor.Job job) {
        return executor.run(A1, CODE, SchedulerTriggerType.SCHEDULED, null, "verified-worker", job);
    }
}
