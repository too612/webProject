package com.main.app.common.scheduler;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;

class ScopedSchedulerLeaseConcurrencyDatabaseTest {
    @Test
    void simultaneousClaimsHaveOneWinnerPerBranchAndOldRunCannotReleaseReclaimedLease() throws Exception {
        String baseUrl = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank(), "Requires a disposable cluster with database creation permission");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        String database = "lease_race_" + UUID.randomUUID().toString().replace("-", "");
        String url = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1) + database;
        try (var admin = DriverManager.getConnection(baseUrl, user, password); var ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + database);
            try {
                var config = new Configuration(new Environment("lease-race", new JdbcTransactionFactory(),
                        new UnpooledDataSource("org.postgresql.Driver", url, user, password)));
                String resource = "mapper/common/scheduler/ScopedSchedulerExecutionMapper.xml";
                try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                    assertThat(input).isNotNull();
                    new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
                }
                var factory = new SqlSessionFactoryBuilder().build(config);
                try (var setup = DriverManager.getConnection(url, user, password); var statement = setup.createStatement()) {
                    for (String table : new String[] { "sys_tenant", "sys_branch", "sys_scheduler_definition", "sys_scheduler_execution" }) {
                        statement.execute(Files.readString(Path.of("docs", "table", table + ".sql")));
                    }
                    setup.setAutoCommit(false);
                    statement.execute("""
                            INSERT INTO sys_tenant(tenant_id,branch_id,tenant_name,created_by) VALUES (101,1,'A','test');
                            INSERT INTO sys_branch(tenant_id,branch_id,branch_name,created_by) VALUES (101,1,'A1','test'),(101,2,'A2','test');
                            INSERT INTO sys_scheduler_definition(tenant_id,branch_id,job_code,job_name,cron_expression,zone_id,
                                lock_timeout_seconds,created_by)
                            SELECT tenant_id,branch_id,'HRM_ASSIGNMENT_SYNC','Synthetic','0 0 * * * *','UTC',60,'test' FROM sys_branch;
                            """);
                    setup.commit();
                }
                var a1 = new TenantScope(101, 1);
                var a2 = new TenantScope(101, 2);
                var first = ScopedSchedulerRun.create(a1, "HRM_ASSIGNMENT_SYNC");
                var second = ScopedSchedulerRun.create(a1, "HRM_ASSIGNMENT_SYNC");
                var ready = new CountDownLatch(2);
                var go = new CountDownLatch(1);
                int firstCount;
                int secondCount;
                try (var workers = Executors.newFixedThreadPool(2)) {
                    var one = workers.submit(() -> {
                        try (var session = factory.openSession(true)) {
                            try (var statement = session.getConnection().createStatement()) {
                                statement.execute("SET statement_timeout='5s'");
                            }
                            ready.countDown();
                            if (!go.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Race start timed out");
                            return session.getMapper(ScopedSchedulerExecutionMapper.class).setAcquireLock(first, "one");
                        }
                    });
                    var two = workers.submit(() -> {
                        try (var session = factory.openSession(true)) {
                            try (var statement = session.getConnection().createStatement()) {
                                statement.execute("SET statement_timeout='5s'");
                            }
                            ready.countDown();
                            if (!go.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Race start timed out");
                            return session.getMapper(ScopedSchedulerExecutionMapper.class).setAcquireLock(second, "two");
                        }
                    });
                    assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                    go.countDown();
                    firstCount = one.get(10, TimeUnit.SECONDS);
                    secondCount = two.get(10, TimeUnit.SECONDS);
                }
                assertThat(firstCount + secondCount).isEqualTo(1);
                var winner = firstCount == 1 ? first : second;
                var loser = firstCount == 1 ? second : first;
                try (var session = factory.openSession(true)) {
                    var mapper = session.getMapper(ScopedSchedulerExecutionMapper.class);
                    assertThat(mapper.setAcquireLock(ScopedSchedulerRun.create(a2, first.jobCode()), "other-branch")).isEqualTo(1);
                    assertThat(mapper.setReleaseLock(loser, "loser")).isZero();
                    try (var statement = session.getConnection().createStatement()) {
                        statement.execute("UPDATE sys_scheduler_definition SET lock_until=clock_timestamp()-interval '1 second' WHERE branch_id=1");
                    }
                    assertThat(mapper.setRenewLock(winner, "expired")).isZero();
                    assertThat(mapper.setAcquireLock(loser, "new-owner")).isEqualTo(1);
                    assertThat(mapper.setReleaseLock(winner, "stale")).isZero();
                    assertThat(mapper.setRenewLock(winner, "stale")).isZero();
                    assertThat(mapper.setRenewLock(loser, "new-owner")).isEqualTo(1);
                }
            } finally {
                ddl.execute("DROP DATABASE " + database);
            }
        }
    }
}
