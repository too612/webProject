package com.main.app.common.scheduler;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.main.app.common.scheduler.dto.SchedulerHistoryDto;
import com.main.app.common.scheduler.dto.SchedulerJobDto;
import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScopedSchedulerExecutorTest {
    private static final TenantScope A1 = new TenantScope(101, 1);
    private static final TenantScope A2 = new TenantScope(101, 2);
    private static final String CODE = "HRM_ASSIGNMENT_SYNC";
    private final ScopedSchedulerExecutionMapper mapper = mock(ScopedSchedulerExecutionMapper.class);
    private final ScopedSchedulerPolicyService policy = mock(ScopedSchedulerPolicyService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
    private final ScheduledFuture<?> future = mock(ScheduledFuture.class);
    private final AtomicReference<Runnable> beat = new AtomicReference<>();
    private final List<String> statuses = new ArrayList<>();
    private ScopedSchedulerExecutor executor;

    @BeforeEach
    void setUp() {
        when(transactions.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        when(policy.evaluate(any(), eq(CODE))).thenReturn(decision(SchedulerPolicyDecision.ALLOWED));
        var job = new SchedulerJobDto();
        job.setZoneId("Asia/Seoul");
        when(mapper.getJobInfo(any(), eq(CODE))).thenReturn(job);
        when(mapper.setAcquireLock(any(), anyString())).thenReturn(1);
        when(mapper.setRenewLock(any(), anyString())).thenReturn(1);
        when(mapper.isLeaseHeld(any())).thenReturn(true);
        when(mapper.setReleaseLock(any(), anyString())).thenReturn(1);
        when(mapper.setStarted(any(), any(), anyString())).thenAnswer(call -> {
            ((SchedulerHistoryDto) call.getArgument(1)).setHistoryId(100L);
            return 1;
        });
        when(mapper.setFinished(any(), any(), anyString())).thenAnswer(call -> {
            statuses.add(((SchedulerHistoryDto) call.getArgument(1)).getStatus());
            return 1;
        });
        doAnswer(call -> {
            beat.set(call.getArgument(0));
            return future;
        }).when(scheduler).scheduleWithFixedDelay(any(), anyLong(), anyLong(), any());
        executor = new ScopedSchedulerExecutor(mapper, policy, transactions, "same-instance", scheduler);
    }

    @Test
    void successfulRunUsesScopeServerZoneFreshTokenAndClosesItsContext() {
        var seen = new AtomicReference<ScopedSchedulerJobContext>();
        Instant scheduledAt = Instant.parse("2026-11-18T00:00:00Z");
        var result = executor.run(A1, CODE, SchedulerTriggerType.SCHEDULED, scheduledAt, "verified", context -> {
            seen.set(context);
            context.ensureLeaseHeld();
            beat.get().run();
            return SchedulerJobResult.of(4, "Applied");
        });
        assertThat(result.scope()).isEqualTo(A1);
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
        assertThat(result.execution().processedCount()).isEqualTo(4);
        assertThat(seen.get().run().scope()).isEqualTo(A1);
        assertThat(seen.get().zoneId()).isEqualTo(ZoneId.of("Asia/Seoul"));
        assertThat(seen.get().scheduledAt()).isEqualTo(scheduledAt);
        assertThat(statuses).containsExactly("SUCCESS");
        verify(mapper).setRenewLock(seen.get().run(), "verified");
        verify(mapper).setReleaseLock(seen.get().run(), "verified");
        assertThatThrownBy(() -> seen.get().ensureLeaseHeld()).isInstanceOf(SchedulerLeaseLostException.class);
    }

    @Test
    void manualIgnoresJobPauseButNeverBusinessHoldOrMissingDefinition() {
        when(policy.evaluate(A1, CODE)).thenReturn(decision(SchedulerPolicyDecision.PAUSED));
        assertThat(run(A1, context -> { fail("Paused job ran automatically"); return null; }).execution().status())
                .isEqualTo(SchedulerExecutionStatus.SKIPPED);
        assertThat(executor.run(A1, CODE, SchedulerTriggerType.MANUAL, null, "verified",
                context -> SchedulerJobResult.empty()).execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
        for (String reason : List.of(SchedulerPolicyDecision.BUSINESS_HOLD, SchedulerPolicyDecision.NOT_CONFIGURED)) {
            when(policy.evaluate(A1, CODE)).thenReturn(decision(reason));
            assertThat(executor.run(A1, CODE, SchedulerTriggerType.MANUAL, null, "verified",
                    context -> { fail("Blocked manual job ran"); return null; }).execution().status())
                    .isEqualTo(SchedulerExecutionStatus.SKIPPED);
        }
    }

    @Test
    void heartbeatLossCannotBecomeSuccessEvenWhenTheJobIgnoresItsCheck() {
        when(mapper.setRenewLock(any(), anyString())).thenReturn(0);
        doReturn(0).when(mapper).setFinished(any(), any(), anyString());
        when(mapper.setAbandoned(any(), any(), anyString())).thenReturn(1);
        var result = run(A1, context -> {
            beat.get().run();
            return SchedulerJobResult.of(8, "Ignored loss");
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(result.execution().processedCount()).isZero();
        verify(mapper).setAbandoned(any(), any(), eq("verified"));
    }

    @Test
    void heartbeatDatabaseErrorStopsTheRunWithoutAnAllowFallback() {
        when(mapper.setRenewLock(any(), anyString())).thenThrow(new DataAccessResourceFailureException("unavailable"));
        var result = run(A1, context -> {
            beat.get().run();
            assertThatThrownBy(context::ensureLeaseHeld).isInstanceOf(SchedulerLeaseLostException.class);
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(statuses).containsExactly("FAILED");
    }

    @Test
    void policyChangesDuringExecutionStopEvenAnOtherwiseSuccessfulJob() {
        var result = run(A1, context -> {
            when(policy.evaluate(A1, CODE)).thenReturn(decision(SchedulerPolicyDecision.BUSINESS_HOLD));
            return SchedulerJobResult.of(1, "Cannot confirm");
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(statuses).containsExactly("FAILED");
    }

    @Test
    void databaseErrorsAndFailedCompletionAreReportedAsFailures() {
        doThrow(new DataAccessResourceFailureException("offline")).when(mapper).setFinished(any(), any(), anyString());
        var result = run(A1, context -> SchedulerJobResult.empty());
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(result.execution().message()).contains("history remains unconfirmed");
        verify(mapper).setReleaseLock(any(), eq("verified"));
    }

    @Test
    void runningGuardIsPerBranchAndNotJustPerJobCode() {
        var result = run(A1, context -> {
            assertThat(run(A1, nested -> { fail("Duplicate ran"); return null; }).execution().status())
                    .isEqualTo(SchedulerExecutionStatus.SKIPPED);
            assertThat(run(A2, nested -> {
                assertThat(nested.run().token()).isNotEqualTo(context.run().token());
                return SchedulerJobResult.empty();
            }).execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
            assertThat(run(new TenantScope(102, 1), nested -> SchedulerJobResult.empty()).execution().status())
                    .isEqualTo(SchedulerExecutionStatus.SUCCESS);
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
    }

    @Test
    void shutdownRejectsNewRunsButKeepsHeartbeatUntilAnAcceptedRunFinishes() {
        var result = run(A1, context -> {
            executor.close();
            verify(scheduler, never()).shutdown();
            beat.get().run();
            assertThat(run(A2, nested -> { fail("Closed executor ran"); return null; }).execution().status())
                    .isEqualTo(SchedulerExecutionStatus.SKIPPED);
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.SUCCESS);
        verify(scheduler).shutdown();
    }

    @Test
    void controlCallsCannotRunInsideAnOuterBusinessTransactionAndActorIsRequired() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThatThrownBy(() -> run(A1, context -> SchedulerJobResult.empty())).isInstanceOf(IllegalStateException.class);
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
        assertThatThrownBy(() -> executor.run(A1, CODE, SchedulerTriggerType.SCHEDULED, null, " ",
                context -> SchedulerJobResult.empty())).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    void transactionGuardRechecksBeforeCommitAndRequiresATransaction() {
        var result = run(A1, context -> {
            assertThatThrownBy(context::guardCurrentTransaction).isInstanceOf(IllegalStateException.class);
            TransactionSynchronizationManager.setActualTransactionActive(true);
            TransactionSynchronizationManager.initSynchronization();
            try {
                context.guardCurrentTransaction();
                when(mapper.isLeaseHeld(any())).thenReturn(false);
                var synchronization = TransactionSynchronizationManager.getSynchronizations().getFirst();
                assertThatThrownBy(() -> synchronization.beforeCommit(false)).isInstanceOf(SchedulerLeaseLostException.class);
            } finally {
                TransactionSynchronizationManager.clearSynchronization();
                TransactionSynchronizationManager.setActualTransactionActive(false);
            }
            return SchedulerJobResult.empty();
        });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
    }

    @Test
    void startFailureNeverExecutesBusinessAndStillReleasesTheLease() {
        doThrow(new DataAccessResourceFailureException("history offline")).when(mapper).setStarted(any(), any(), anyString());
        var result = run(A1, context -> { fail("Start failed but business ran"); return null; });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        verify(mapper).setReleaseLock(any(), eq("verified"));
        verify(scheduler, never()).scheduleWithFixedDelay(any(), anyLong(), anyLong(), any());
    }

    @Test
    void heartbeatSchedulingFailureFailsItsStartedHistoryAndReleasesLease() {
        doThrow(new java.util.concurrent.RejectedExecutionException("scheduler unavailable"))
                .when(scheduler).scheduleWithFixedDelay(any(), anyLong(), anyLong(), any());
        var result = run(A1, context -> { fail("No heartbeat but business ran"); return null; });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        assertThat(statuses).containsExactly("FAILED");
        verify(mapper).setReleaseLock(any(), eq("verified"));
    }

    @Test
    void policyDatabaseFailureNeverAcquiresOrRunsWork() {
        when(policy.evaluate(A1, CODE)).thenThrow(new SchedulerPolicyUnavailableException("offline", new IllegalStateException()));
        var result = run(A1, context -> { fail("Policy could not be checked"); return null; });
        assertThat(result.execution().status()).isEqualTo(SchedulerExecutionStatus.FAILED);
        verifyNoInteractions(mapper);
    }

    private ScopedSchedulerExecutor.Result run(TenantScope scope, ScopedSchedulerExecutor.Job job) {
        return executor.run(scope, CODE, SchedulerTriggerType.SCHEDULED, null, "verified", job);
    }

    private static SchedulerPolicyDecision decision(String reason) {
        return new SchedulerPolicyDecision(CODE, reason.equals(SchedulerPolicyDecision.ALLOWED), reason, reason);
    }
}
