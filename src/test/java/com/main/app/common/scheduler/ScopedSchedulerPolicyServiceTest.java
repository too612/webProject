package com.main.app.common.scheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import com.main.app.common.tenant.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ScopedSchedulerPolicyServiceTest {
    private static final TenantScope SCOPE = new TenantScope(101, 2);
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-17T00:00:00Z");
    private final ScopedSchedulerPolicyMapper mapper = mock(ScopedSchedulerPolicyMapper.class);
    private final ScopedSchedulerPolicyService service = new ScopedSchedulerPolicyService(
            mapper, Clock.fixed(Instant.from(NOW), ZoneOffset.UTC));

    @Test
    void forwardsExactScopeAndServerTimeToSeparateAutomaticAndManualQueries() {
        when(mapper.evaluate(SCOPE, "HRM_ASSIGNMENT_SYNC", NOW)).thenReturn(
                new SchedulerPolicyDecision("HRM_ASSIGNMENT_SYNC", false, SchedulerPolicyDecision.PAUSED, "Paused"));
        when(mapper.evaluateBusinessHold(SCOPE, "HRM_ASSIGNMENT", NOW)).thenReturn(
                new SchedulerPolicyDecision("HRM_ASSIGNMENT", true, SchedulerPolicyDecision.ALLOWED, null));
        assertThat(service.isEnabled(SCOPE, "HRM_ASSIGNMENT_SYNC")).isFalse();
        assertThat(service.isApplyAllowed(SCOPE, "HRM_ASSIGNMENT")).isTrue();
        verify(mapper).evaluate(SCOPE, "HRM_ASSIGNMENT_SYNC", NOW);
        verify(mapper).evaluateBusinessHold(SCOPE, "HRM_ASSIGNMENT", NOW);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void databaseErrorsAndMissingDecisionsNeverBecomeExecutionPermission() {
        var failure = new DataAccessResourceFailureException("test unavailable");
        when(mapper.evaluate(SCOPE, "HRM_ASSIGNMENT_SYNC", NOW)).thenThrow(failure);
        when(mapper.evaluateBusinessHold(SCOPE, "HRM_ASSIGNMENT", NOW)).thenThrow(failure);
        assertThatThrownBy(() -> service.isEnabled(SCOPE, "HRM_ASSIGNMENT_SYNC"))
                .isInstanceOf(SchedulerPolicyUnavailableException.class).hasCause(failure);
        assertThatThrownBy(() -> service.isApplyAllowed(SCOPE, "HRM_ASSIGNMENT"))
                .isInstanceOf(SchedulerPolicyUnavailableException.class).hasCause(failure);
        reset(mapper);
        assertThatThrownBy(() -> service.isEnabled(SCOPE, "HRM_ASSIGNMENT_SYNC"))
                .isInstanceOf(SchedulerPolicyUnavailableException.class).hasCauseInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.isApplyAllowed(SCOPE, "HRM_ASSIGNMENT"))
                .isInstanceOf(SchedulerPolicyUnavailableException.class).hasCauseInstanceOf(NullPointerException.class);
    }

    @Test
    void absentScopeAndInvalidCodesAreRejectedBeforeDatabaseAccess() {
        assertThatThrownBy(() -> service.isEnabled(null, "HRM_ASSIGNMENT_SYNC")).isInstanceOf(NullPointerException.class);
        for (String code : new String[] { null, "", " ", "lower_case", " CODE", "CODE " }) {
            assertThatThrownBy(() -> service.evaluate(SCOPE, code)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.evaluateBusinessHold(SCOPE, code)).isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(mapper);
    }
}
