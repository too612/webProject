package com.main.app.common.scheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;

import com.main.app.common.scheduler.ScopedSchedulerExecutor.Job;
import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScopedSchedulerRegistrarTest {
    private static final String CODE = "HRM_ASSIGNMENT_SYNC";
    private static final String ACTOR = "verified-system-scheduler";
    private static final Instant NOW = Instant.parse("2026-11-18T00:00:00Z");
    private final ScopedSchedulerRegistrationMapper mapper = mock(ScopedSchedulerRegistrationMapper.class);
    private final ScopedSchedulerExecutor executor = mock(ScopedSchedulerExecutor.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final Job job = context -> SchedulerJobResult.empty();
    private final List<Runnable> cronTasks = new ArrayList<>();
    private final List<Runnable> immediateTasks = new ArrayList<>();
    private final List<ScheduledFuture<?>> futures = new ArrayList<>();
    private ScopedSchedulerRegistrar registrar;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        when(scheduler.schedule(any(Runnable.class), any(Trigger.class))).thenAnswer(call -> {
            cronTasks.add(call.getArgument(0));
            ScheduledFuture<?> future = mock(ScheduledFuture.class);
            futures.add(future);
            return future;
        });
        when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
            immediateTasks.add(call.getArgument(0));
            return mock(ScheduledFuture.class);
        });
        registrar = new ScopedSchedulerRegistrar(mapper, executor, scheduler, Map.of(CODE, job),
                Clock.fixed(NOW, ZoneOffset.UTC), ACTOR);
    }

    @Test
    void identicalJobsRegisterIndependentlyByTenantAndBranchAndInvokeTheScopedExecutor() {
        when(mapper.getActiveDefinitions()).thenReturn(List.of(
                definition(101, 1, true), definition(101, 2, true), definition(102, 1, true)));

        assertThat(registrar.refresh()).isTrue();
        assertThat(registrar.getRegisteredKeys()).containsExactly(
                key(101, 1), key(101, 2), key(102, 1));
        assertThat(cronTasks).hasSize(3);

        cronTasks.get(1).run();
        verify(executor).run(new TenantScope(101, 2), CODE, SchedulerTriggerType.SCHEDULED, NOW, ACTOR, job);
    }

    @Test
    void unchangedDefinitionsDoNotDuplicateRegistrationAndChangedCronReplacesOnlyItsScope() {
        var first = definition(101, 1, true);
        var other = definition(101, 2, true);
        when(mapper.getActiveDefinitions()).thenReturn(List.of(first, other));
        assertThat(registrar.refresh()).isTrue();
        assertThat(registrar.refresh()).isTrue();
        verify(scheduler, times(2)).schedule(any(Runnable.class), any(Trigger.class));

        first.setCronExpression("0 15 * * * *");
        assertThat(registrar.refresh()).isTrue();
        verify(futures.getFirst()).cancel(false);
        assertThat(registrar.getRegisteredKeys()).containsExactly(key(101, 1), key(101, 2));
        verify(scheduler, times(3)).schedule(any(Runnable.class), any(Trigger.class));
    }

    @Test
    void databaseFailureRetainsExistingRegistrationsWithoutCancellingThem() {
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition(101, 1, true)))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));
        assertThat(registrar.refresh()).isTrue();
        ScheduledFuture<?> future = futures.getFirst();

        assertThat(registrar.refresh()).isFalse();
        assertThat(registrar.getRegisteredKeys()).containsExactly(key(101, 1));
        verify(future, never()).cancel(false);
    }

    @Test
    void disabledDeletedAndInactiveDefinitionsAreRemovedFromReconciledRegistrations() {
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition(101, 1, true), definition(101, 2, true)));
        assertThat(registrar.refresh()).isTrue();
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition(101, 2, false)));

        assertThat(registrar.refresh()).isTrue();
        assertThat(registrar.getRegisteredKeys()).isEmpty();
        verify(futures.get(0)).cancel(false);
        verify(futures.get(1)).cancel(false);
    }

    @Test
    void startupAndCatchupTriggersAreScopedToTheirDefinitionAndUseItsZone() {
        var startup = definition(101, 1, true);
        startup.setRunOnStartup(true);
        var catchup = definition(101, 2, true);
        catchup.setZoneId("Asia/Seoul");
        catchup.setCatchupEnabled(true);
        catchup.setLastSuccessAt(OffsetDateTime.parse("2026-11-17T14:59:00Z"));
        when(mapper.getActiveDefinitions()).thenReturn(List.of(startup, catchup));

        assertThat(registrar.refresh()).isTrue();
        assertThat(immediateTasks).hasSize(2);
        immediateTasks.forEach(Runnable::run);
        verify(executor).run(new TenantScope(101, 1), CODE, SchedulerTriggerType.STARTUP, NOW, ACTOR, job);
        verify(executor).run(new TenantScope(101, 2), CODE, SchedulerTriggerType.CATCHUP, NOW, ACTOR, job);
    }

    @Test
    void invalidCronUnregistersStaleScheduleInsteadOfKeepingOldConfiguration() {
        var definition = definition(101, 1, true);
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition));
        assertThat(registrar.refresh()).isTrue();
        definition.setCronExpression("not a cron");

        assertThat(registrar.refresh()).isTrue();
        assertThat(registrar.getRegisteredKeys()).isEmpty();
        verify(futures.getFirst()).cancel(false);
    }

    @Test
    void nullOrDuplicateSnapshotIsRejectedWithoutReplacingTheKnownGoodRegistrations() {
        var definition = definition(101, 1, true);
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition), null, List.of(definition, definition));
        assertThat(registrar.refresh()).isTrue();
        ScheduledFuture<?> future = futures.getFirst();

        assertThat(registrar.refresh()).isFalse();
        assertThat(registrar.refresh()).isFalse();
        assertThat(registrar.getRegisteredKeys()).containsExactly(key(101, 1));
        verify(future, never()).cancel(false);
        verify(scheduler, times(1)).schedule(any(Runnable.class), any(Trigger.class));
    }

    @Test
    void closingCancelsEveryRegistrationAndQueuedCallbacksNoLongerInvokeTheExecutor() {
        when(mapper.getActiveDefinitions()).thenReturn(List.of(definition(101, 1, true)));
        assertThat(registrar.refresh()).isTrue();
        registrar.close();

        assertThat(registrar.getRegisteredKeys()).isEmpty();
        cronTasks.getFirst().run();
        verify(futures.getFirst()).cancel(false);
        verifyNoInteractions(executor);
        assertThat(registrar.refresh()).isFalse();
    }

    @Test
    void catchupIncludesDueInstantAndDoesNotUseAnOtherBranchesLastSuccess() {
        var definition = definition(101, 1, true);
        definition.setCronExpression("0 0 0 * * *");
        definition.setZoneId("Asia/Seoul");
        definition.setLastSuccessAt(OffsetDateTime.parse("2026-11-17T14:59:00Z"));
        assertThat(ScopedSchedulerRegistrar.isCatchupRequired(definition, Instant.parse("2026-11-17T15:00:00Z"))).isTrue();
        assertThat(ScopedSchedulerRegistrar.isCatchupRequired(definition, Instant.parse("2026-11-17T14:59:59Z"))).isFalse();
    }

    private static ScopedSchedulerDefinition definition(long tenant, long branch, boolean enabled) {
        var row = new ScopedSchedulerDefinition();
        row.setTenantId(tenant);
        row.setBranchId(branch);
        row.setJobCode(CODE);
        row.setCronExpression("0 0/30 * * * *");
        row.setZoneId("UTC");
        row.setEnabled(enabled);
        row.setRunOnStartup(false);
        row.setCatchupEnabled(false);
        return row;
    }

    private static ScopedSchedulerRegistrationKey key(long tenant, long branch) {
        return new ScopedSchedulerRegistrationKey(new TenantScope(tenant, branch), CODE);
    }
}
