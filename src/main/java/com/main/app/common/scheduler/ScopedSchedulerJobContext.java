package com.main.app.common.scheduler;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public record ScopedSchedulerJobContext(ScopedSchedulerRun run, SchedulerTriggerType triggerType,
        Instant scheduledAt, ZoneId zoneId, long historyId, Runnable leaseCheck) {
    public ScopedSchedulerJobContext {
        Objects.requireNonNull(run, "run is required");
        Objects.requireNonNull(leaseCheck, "leaseCheck is required");
    }

    public void ensureLeaseHeld() {
        leaseCheck.run();
    }

    public void guardCurrentTransaction() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("An active business transaction is required");
        }
        ensureLeaseHeld();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void beforeCommit(boolean readOnly) {
                ensureLeaseHeld();
            }
        });
    }
}
