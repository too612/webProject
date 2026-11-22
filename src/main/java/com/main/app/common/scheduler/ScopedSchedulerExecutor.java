package com.main.app.common.scheduler;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.main.app.common.scheduler.dto.SchedulerHistoryDto;
import com.main.app.common.tenant.TenantScope;

// Deliberately not a Spring component: scope-aware registration and authorization are not connected yet.
public final class ScopedSchedulerExecutor implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ScopedSchedulerExecutor.class);
    private final ScopedSchedulerExecutionMapper mapper;
    private final ScopedSchedulerPolicyService policy;
    private final TransactionTemplate controlTransaction;
    private final ScheduledExecutorService heartbeat;
    private final String instanceId;
    private final Set<JobKey> running = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    public ScopedSchedulerExecutor(ScopedSchedulerExecutionMapper mapper, ScopedSchedulerPolicyService policy,
            PlatformTransactionManager transactions, String instanceId) {
        this(mapper, policy, transactions, instanceId,
                Executors.newScheduledThreadPool(2, Thread.ofPlatform().daemon().name("scoped-scheduler-heartbeat-", 0).factory()));
    }

    ScopedSchedulerExecutor(ScopedSchedulerExecutionMapper mapper, ScopedSchedulerPolicyService policy,
            PlatformTransactionManager transactions, String instanceId, ScheduledExecutorService heartbeat) {
        this.mapper = Objects.requireNonNull(mapper);
        this.policy = Objects.requireNonNull(policy);
        this.heartbeat = Objects.requireNonNull(heartbeat);
        if (instanceId == null || instanceId.isBlank() || instanceId.length() > 150) {
            throw new IllegalArgumentException("A valid instanceId is required");
        }
        this.instanceId = instanceId;
        controlTransaction = new TransactionTemplate(Objects.requireNonNull(transactions));
        controlTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        controlTransaction.setTimeout(10);
    }

    public Result run(TenantScope scope, String jobCode, SchedulerTriggerType trigger, Instant scheduledAt,
            String actor, Job job) {
        var run = ScopedSchedulerRun.create(scope, jobCode);
        Objects.requireNonNull(trigger, "trigger is required");
        Objects.requireNonNull(job, "job is required");
        if (actor == null || actor.isBlank() || actor.length() > 100) {
            throw new IllegalArgumentException("A verified actor is required");
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Invoke the executor outside business transactions");
        }
        var key = new JobKey(scope, jobCode);
        if (closed) return skipped(run, "Executor is closed");
        if (!running.add(key)) return skipped(run, "Job is already running in this branch");
        try {
            if (closed) return skipped(run, "Executor is closed");
            return execute(run, trigger, scheduledAt, actor, job);
        } finally {
            running.remove(key);
            if (closed && running.isEmpty()) heartbeat.shutdown();
        }
    }

    private Result execute(ScopedSchedulerRun run, SchedulerTriggerType trigger, Instant scheduledAt, String actor, Job job) {
        boolean acquired = false;
        Lease lease = null;
        ScheduledFuture<?> future = null;
        var history = new SchedulerHistoryDto();
        history.setTriggerType(trigger.name());
        history.setInstanceId(instanceId);
        history.setScheduledAt(scheduledAt == null ? null : scheduledAt.atOffset(ZoneOffset.UTC));
        try {
            var decision = decision(run, trigger);
            if (!decision.allowed()) return skipped(run, decision.message());
            var definition = tx(() -> mapper.getJobInfo(run.scope(), run.jobCode()));
            if (definition == null) return skipped(run, "Job is not configured in this branch");
            ZoneId zone = ZoneId.of(Objects.requireNonNull(definition.getZoneId(), "Job zone is required"));
            if (tx(() -> mapper.setAcquireLock(run, actor)) != 1) return skipped(run, "Lease is held or job scope is inactive");
            acquired = true;
            decision = decision(run, trigger);
            if (!decision.allowed()) return skipped(run, decision.message());
            requireChanged(tx(() -> mapper.setStarted(run, history, actor)), run, "Execution start was rejected");
            Objects.requireNonNull(history.getHistoryId(), "Execution history ID was not generated");
            lease = new Lease(run, trigger, actor, Thread.currentThread());
            var held = lease;
            // All DB lease durations are at least 60 seconds; this also handles duration reductions during a run.
            future = Objects.requireNonNull(heartbeat.scheduleWithFixedDelay(held::beat, 20, 20, TimeUnit.SECONDS),
                    "Heartbeat was not scheduled");
            var context = new ScopedSchedulerJobContext(run, trigger, scheduledAt, zone, history.getHistoryId(), held::ensure);
            context.ensureLeaseHeld();
            SchedulerJobResult result = Objects.requireNonNull(job.execute(context), "Job must return a result");
            if (result.processedCount() < 0) throw new IllegalStateException("Processed count cannot be negative");
            future.cancel(false);
            held.stop();
            context.ensureLeaseHeld();
            history.setStatus(SchedulerExecutionStatus.SUCCESS.name());
            history.setProcessedCount(result.processedCount());
            history.setMessage(SchedulerJobExecutor.truncate(result.message()));
            requireChanged(tx(() -> mapper.setFinished(run, history, actor)), run, "Execution completion was rejected");
            return result(run, SchedulerExecutionStatus.SUCCESS, history.getHistoryId(), result.processedCount(), history.getMessage());
        } catch (Exception | Error failure) {
            if (future != null) future.cancel(false);
            if (lease != null) {
                lease.stop();
                lease.clearOwnInterrupt();
            }
            log.error("[ScopedScheduler] {} execution failed", run, failure);
            String message = SchedulerJobExecutor.errorText(failure);
            if (history.getHistoryId() != null) message = recordFailure(run, history, actor, message);
            if (failure instanceof Error error) throw error;
            return result(run, SchedulerExecutionStatus.FAILED, history.getHistoryId(), 0, message);
        } finally {
            if (lease != null) lease.close();
            if (acquired) {
                try {
                    if (tx(() -> mapper.setReleaseLock(run, actor)) != 1) {
                        log.warn("[ScopedScheduler] {} release did not match the current owner", run);
                    }
                } catch (RuntimeException failure) {
                    log.error("[ScopedScheduler] {} release failed; lease must expire or be reconciled", run, failure);
                }
            }
        }
    }

    private String recordFailure(ScopedSchedulerRun run, SchedulerHistoryDto history, String actor, String message) {
        history.setStatus(SchedulerExecutionStatus.FAILED.name());
        history.setProcessedCount(0);
        history.setErrorMessage(message);
        try {
            int changed = tx(() -> mapper.setFinished(run, history, actor));
            if (changed == 0) changed = tx(() -> mapper.setAbandoned(run, history, actor));
            if (changed != 1) throw new IllegalStateException("Failure history was not updated");
            return message;
        } catch (RuntimeException failure) {
            log.error("[ScopedScheduler] {} failure history remains unconfirmed", run, failure);
            return SchedulerJobExecutor.truncate("Failure history remains unconfirmed: " + message);
        }
    }

    private SchedulerPolicyDecision decision(ScopedSchedulerRun run, SchedulerTriggerType trigger) {
        SchedulerPolicyDecision decision = tx(() -> policy.evaluate(run.scope(), run.jobCode()));
        if (trigger == SchedulerTriggerType.MANUAL && (SchedulerPolicyDecision.DISABLED.equals(decision.reasonCode())
                || SchedulerPolicyDecision.PAUSED.equals(decision.reasonCode()))) {
            return new SchedulerPolicyDecision(run.jobCode(), true, SchedulerPolicyDecision.ALLOWED, null);
        }
        return decision;
    }

    private <T> T tx(Supplier<T> operation) {
        return controlTransaction.execute(status -> operation.get());
    }

    private static void requireChanged(int changed, ScopedSchedulerRun run, String message) {
        if (changed != 1) throw new SchedulerLeaseLostException(run.jobCode(), run.scope() + ": " + message);
    }

    private Result skipped(ScopedSchedulerRun run, String reason) {
        log.warn("[ScopedScheduler] {} skipped: {}", run, reason);
        return result(run, SchedulerExecutionStatus.SKIPPED, null, 0, reason);
    }

    private static Result result(ScopedSchedulerRun run, SchedulerExecutionStatus status, Long historyId, int count, String message) {
        return new Result(run.scope(), new SchedulerExecutionResult(run.jobCode(), status, historyId, count, message));
    }

    @Override
    public void close() {
        closed = true;
        if (running.isEmpty()) heartbeat.shutdown();
    }

    public record Result(TenantScope scope, SchedulerExecutionResult execution) {}

    @FunctionalInterface
    public interface Job {
        SchedulerJobResult execute(ScopedSchedulerJobContext context) throws Exception;
    }

    private record JobKey(TenantScope scope, String code) {}

    private final class Lease {
        private final ScopedSchedulerRun run;
        private final SchedulerTriggerType trigger;
        private final String actor;
        private final Thread worker;
        private boolean stopped;
        private boolean finished;
        private String lost;
        private boolean interruptedWorker;

        private Lease(ScopedSchedulerRun run, SchedulerTriggerType trigger, String actor, Thread worker) {
            this.run = run;
            this.trigger = trigger;
            this.actor = actor;
            this.worker = worker;
        }

        synchronized void beat() {
            if (stopped || lost != null) return;
            try {
                requireChanged(tx(() -> mapper.setRenewLock(run, actor)), run, "Heartbeat was rejected");
            } catch (RuntimeException failure) {
                lose(failure);
            }
        }

        synchronized void ensure() {
            if (finished || lost != null) throw new SchedulerLeaseLostException(run.jobCode(), run.scope() + ": " + lost);
            try {
                if (!tx(() -> mapper.isLeaseHeld(run))) {
                    throw new SchedulerLeaseLostException(run.jobCode(), "Live lease was not found in " + run.scope());
                }
                var check = decision(run, trigger);
                if (!check.allowed()) throw new IllegalStateException("Policy rejected execution: " + check.message());
            } catch (RuntimeException failure) {
                lose(failure);
                throw failure;
            }
        }

        private void lose(RuntimeException failure) {
            if (lost != null) return;
            lost = SchedulerJobExecutor.errorText(failure);
            log.error("[ScopedScheduler] {} lease/policy verification failed", run, failure);
            if (Thread.currentThread() != worker) {
                interruptedWorker = true;
                worker.interrupt();
            }
        }

        synchronized void stop() {
            stopped = true;
        }

        synchronized void close() {
            stopped = true;
            finished = true;
            clearOwnInterrupt();
        }

        synchronized void clearOwnInterrupt() {
            if (interruptedWorker && Thread.currentThread() == worker) Thread.interrupted();
        }
    }
}
