package com.main.app.common.scheduler;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.CronTrigger;

import com.main.app.common.scheduler.ScopedSchedulerExecutor.Job;

// Explicit configuration only; the existing global scheduler remains untouched.
public final class ScopedSchedulerRegistrar implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ScopedSchedulerRegistrar.class);
    private static final Comparator<ScopedSchedulerRegistrationKey> KEY_ORDER = Comparator
            .comparingLong((ScopedSchedulerRegistrationKey key) -> key.scope().tenantId())
            .thenComparingLong(key -> key.scope().branchId())
            .thenComparing(ScopedSchedulerRegistrationKey::jobCode);
    private final ScopedSchedulerRegistrationMapper mapper;
    private final ScopedSchedulerExecutor executor;
    private final TaskScheduler taskScheduler;
    private final Map<String, Job> jobs;
    private final Clock clock;
    private final String actor;
    private final Map<ScopedSchedulerRegistrationKey, Registration> registrations = new ConcurrentHashMap<>();
    private final Set<String> warnedCodes = ConcurrentHashMap.newKeySet();
    private boolean startupHandled;
    private volatile boolean closed;

    public ScopedSchedulerRegistrar(ScopedSchedulerRegistrationMapper mapper, ScopedSchedulerExecutor executor,
            TaskScheduler taskScheduler, Map<String, Job> jobs, Clock clock, String actor) {
        this.mapper = Objects.requireNonNull(mapper);
        this.executor = Objects.requireNonNull(executor);
        this.taskScheduler = Objects.requireNonNull(taskScheduler);
        this.clock = Objects.requireNonNull(clock);
        if (actor == null || actor.isBlank() || actor.length() > 100) {
            throw new IllegalArgumentException("A verified scheduler actor is required");
        }
        this.actor = actor;
        var known = new TreeMap<String, Job>();
        Objects.requireNonNull(jobs, "jobs are required").forEach((code, job) -> {
            if (code == null || !code.matches("^[A-Z][A-Z0-9_]{1,49}$") || job == null) {
                throw new IllegalArgumentException("Scheduler jobs require valid codes and implementations");
            }
            known.put(code, job);
        });
        this.jobs = Collections.unmodifiableMap(known);
    }

    public synchronized boolean refresh() {
        if (closed) return false;
        List<ScopedSchedulerDefinition> rows;
        Map<ScopedSchedulerRegistrationKey, ScopedSchedulerDefinition> definitions = new TreeMap<>(KEY_ORDER);
        try {
            rows = Objects.requireNonNull(mapper.getActiveDefinitions(), "Scoped scheduler definition query returned null");
            for (var row : rows) {
                Objects.requireNonNull(row, "Scoped scheduler definition query returned a null row");
                var key = row.registrationKey();
                if (definitions.putIfAbsent(key, row) != null) {
                    throw new IllegalStateException("Duplicate scoped scheduler definition: " + key);
                }
            }
        } catch (RuntimeException failure) {
            log.error("[ScopedScheduler] Definition refresh failed; retaining {} registrations",
                    registrations.size(), failure);
            return false;
        }

        var retained = new TreeSet<>(KEY_ORDER);
        for (var entry : definitions.entrySet()) {
            var definition = entry.getValue();
            var job = jobs.get(entry.getKey().jobCode());
            if (job == null) {
                warnOnce("unknown:" + entry.getKey().jobCode(), "No scoped implementation for job {}; ignoring it",
                        entry.getKey().jobCode());
                continue;
            }
            warnedCodes.remove("unknown:" + entry.getKey().jobCode());
            if (!Boolean.TRUE.equals(definition.getEnabled())) continue;
            if (register(definition, job)) retained.add(entry.getKey());
        }
        for (var key : Set.copyOf(registrations.keySet())) {
            if (!retained.contains(key)) cancel(key, "정의 비활성·삭제 또는 설정 오류");
        }

        if (!startupHandled) {
            startupHandled = true;
            triggerStartup(definitions);
        }
        return true;
    }

    private boolean register(ScopedSchedulerDefinition definition, Job job) {
        var key = definition.registrationKey();
        String expression = definition.getCronExpression() == null ? "" : definition.getCronExpression().trim();
        ZoneId zone;
        try {
            if (expression.isEmpty() || definition.getZoneId() == null || definition.getZoneId().isBlank()) {
                throw new IllegalArgumentException("Cron expression and zone are required");
            }
            CronExpression.parse(expression);
            zone = ZoneId.of(definition.getZoneId());
        } catch (IllegalArgumentException | DateTimeException failure) {
            log.error("[ScopedScheduler] {} cron/zone is invalid; unregistering (cron='{}', zone='{}'): {}",
                    key, expression, definition.getZoneId(), failure.getMessage());
            cancel(key, "설정 오류");
            return false;
        }
        Registration existing = registrations.get(key);
        if (existing != null && existing.cron().equals(expression) && existing.zone().equals(zone)
                && !existing.future().isDone()) return true;

        ScheduledFuture<?> future;
        try {
            future = taskScheduler.schedule(() -> runSafely(key, SchedulerTriggerType.SCHEDULED, job),
                    new CronTrigger(expression, zone));
        } catch (RuntimeException failure) {
            log.error("[ScopedScheduler] {} registration failed; unregistering stale schedule", key, failure);
            cancel(key, "등록 실패");
            return false;
        }
        if (future == null) {
            log.error("[ScopedScheduler] {} has no next execution and was not registered", key);
            cancel(key, "다음 실행 없음");
            return false;
        }
        registrations.put(key, new Registration(expression, zone, future));
        if (existing != null) existing.future().cancel(false);
        log.info("[ScopedScheduler] {} registered (cron='{}', zone={})", key, expression, zone);
        return true;
    }

    private void triggerStartup(Map<ScopedSchedulerRegistrationKey, ScopedSchedulerDefinition> definitions) {
        Instant now = clock.instant();
        for (var entry : definitions.entrySet()) {
            var key = entry.getKey();
            var definition = entry.getValue();
            if (!Boolean.TRUE.equals(definition.getEnabled()) || !registrations.containsKey(key)) continue;
            SchedulerTriggerType trigger = null;
            if (Boolean.TRUE.equals(definition.getRunOnStartup())) {
                trigger = SchedulerTriggerType.STARTUP;
            } else if (Boolean.TRUE.equals(definition.getCatchupEnabled())
                    && isCatchupRequired(definition, now)) {
                trigger = SchedulerTriggerType.CATCHUP;
            }
            if (trigger != null) {
                var job = jobs.get(key.jobCode());
                var type = trigger;
                log.info("[ScopedScheduler] {} {} startup execution queued", key, type);
                try {
                    if (taskScheduler.schedule(() -> runSafely(key, type, job), now) == null) {
                        log.error("[ScopedScheduler] {} {} startup execution was not scheduled", key, type);
                    }
                } catch (RuntimeException failure) {
                    log.error("[ScopedScheduler] {} {} startup execution could not be scheduled", key, type, failure);
                }
            }
        }
    }

    static boolean isCatchupRequired(ScopedSchedulerDefinition definition, Instant now) {
        try {
            var cron = CronExpression.parse(definition.getCronExpression().trim());
            var zone = ZoneId.of(definition.getZoneId());
            if (definition.getLastSuccessAt() == null) return true;
            ZonedDateTime next = cron.next(definition.getLastSuccessAt().atZoneSameInstant(zone));
            return next != null && !next.toInstant().isAfter(now);
        } catch (RuntimeException failure) {
            return false;
        }
    }

    private void runSafely(ScopedSchedulerRegistrationKey key, SchedulerTriggerType trigger, Job job) {
        if (closed) return;
        try {
            executor.run(key.scope(), key.jobCode(), trigger, clock.instant(), actor, job);
        } catch (RuntimeException failure) {
            log.error("[ScopedScheduler] {} {} execution failed", key, trigger, failure);
        }
    }

    private void cancel(ScopedSchedulerRegistrationKey key, String reason) {
        var registration = registrations.remove(key);
        if (registration != null) {
            registration.future().cancel(false);
            log.info("[ScopedScheduler] {} registration cancelled ({})", key, reason);
        }
    }

    private void warnOnce(String key, String message, Object arg) {
        if (warnedCodes.add(key)) log.warn("[ScopedScheduler] " + message, arg);
    }

    public synchronized Set<ScopedSchedulerRegistrationKey> getRegisteredKeys() {
        var keys = new TreeSet<>(KEY_ORDER);
        keys.addAll(registrations.keySet());
        return Collections.unmodifiableSet(keys);
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        for (var key : Set.copyOf(registrations.keySet())) cancel(key, "종료");
    }

    private record Registration(String cron, ZoneId zone, ScheduledFuture<?> future) {}
}
