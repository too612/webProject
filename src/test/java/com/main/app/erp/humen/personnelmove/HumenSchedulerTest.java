package com.main.app.erp.humen.personnelmove;

import com.main.app.common.tenant.TenantScope;
import com.main.app.common.scheduler.*;
import com.main.app.erp.humen.HumenScheduler;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HumenSchedulerTest {
    private static final TenantScope TENANT = new TenantScope(101, 1);

    private final PersonnelMoveMapper mapper = mock(PersonnelMoveMapper.class);
    private final AssignmentApplyService apply = mock(AssignmentApplyService.class);
    private final SchedulerLease lease = mock(SchedulerLease.class);
    private final SchedulerJobContext context = new SchedulerJobContext("HRM_ASSIGNMENT_SYNC",
            SchedulerTriggerType.SCHEDULED, Instant.now(), ZoneId.of("Asia/Seoul"), 1L, lease);
    private final HumenScheduler scheduler = new HumenScheduler(mapper, apply);

    private static java.util.List<com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.SyncTarget> targets(String... keys) {
        return java.util.Arrays.stream(keys).map(key -> new com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.SyncTarget(101, 1, key)).toList();
    }

    @Test
    void personFailureDoesNotPreventOthersButFinalResultIsFailure() {
        when(mapper.selectSyncTargets()).thenReturn(targets("first", "second", "third"));
        when(apply.synchronizePerson(org.mockito.ArgumentMatchers.eq(TENANT), eq("first"), any(Runnable.class))).thenReturn(1);
        when(apply.synchronizePerson(org.mockito.ArgumentMatchers.eq(TENANT), eq("second"), any(Runnable.class))).thenThrow(new IllegalStateException("invalid code"));
        when(apply.synchronizePerson(org.mockito.ArgumentMatchers.eq(TENANT), eq("third"), any(Runnable.class))).thenReturn(2);
        assertThatThrownBy(() -> scheduler.execute(context)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("반영 3건").hasMessageContaining("실패 1명");
        verify(apply).synchronizePerson(org.mockito.ArgumentMatchers.eq(TENANT), eq("third"), any(Runnable.class));
        verify(lease, times(7)).ensureHeld();
    }

    @Test
    void lostLeaseAbortsWithoutTryingNextPerson() {
        when(mapper.selectSyncTargets()).thenReturn(targets("first", "second"));
        doThrow(new SchedulerLeaseLostException("HRM_ASSIGNMENT_SYNC", "lost")).when(lease).ensureHeld();
        assertThatThrownBy(() -> scheduler.execute(context)).isInstanceOf(SchedulerLeaseLostException.class);
        verifyNoInteractions(apply);
    }

    @Test
    void successCountsAppliedRowsAndChecksLeaseAroundEveryPerson() {
        when(mapper.selectSyncTargets()).thenReturn(targets("first", "second"));
        when(apply.synchronizePerson(org.mockito.ArgumentMatchers.eq(TENANT), anyString(), any(Runnable.class))).thenReturn(2);
        assertThat(scheduler.execute(context).processedCount()).isEqualTo(4);
        verify(lease, times(4)).ensureHeld();
    }
}
