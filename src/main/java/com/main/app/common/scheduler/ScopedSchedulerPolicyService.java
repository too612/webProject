package com.main.app.common.scheduler;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.main.app.common.tenant.TenantScope;

@Service
public class ScopedSchedulerPolicyService {
    private final ScopedSchedulerPolicyMapper mapper;
    private final Clock clock;

    @Autowired
    public ScopedSchedulerPolicyService(ScopedSchedulerPolicyMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    ScopedSchedulerPolicyService(ScopedSchedulerPolicyMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public SchedulerPolicyDecision evaluate(TenantScope scope, String jobCode) {
        requireScopeAndCode(scope, jobCode);
        try {
            return Objects.requireNonNull(mapper.evaluate(scope, jobCode, OffsetDateTime.now(clock)),
                    "Scheduler policy query returned no decision");
        } catch (RuntimeException e) {
            throw new SchedulerPolicyUnavailableException("사업장 스케줄 정책을 조회할 수 없습니다: " + scope + ", " + jobCode, e);
        }
    }

    public SchedulerPolicyDecision evaluateBusinessHold(TenantScope scope, String businessCode) {
        requireScopeAndCode(scope, businessCode);
        try {
            return Objects.requireNonNull(mapper.evaluateBusinessHold(scope, businessCode, OffsetDateTime.now(clock)),
                    "Business hold query returned no decision");
        } catch (RuntimeException e) {
            throw new SchedulerPolicyUnavailableException("사업장 업무 보류를 조회할 수 없습니다: " + scope + ", " + businessCode, e);
        }
    }

    public boolean isEnabled(TenantScope scope, String jobCode) {
        return evaluate(scope, jobCode).allowed();
    }

    public boolean isApplyAllowed(TenantScope scope, String businessCode) {
        return evaluateBusinessHold(scope, businessCode).allowed();
    }

    private static void requireScopeAndCode(TenantScope scope, String code) {
        Objects.requireNonNull(scope, "scope is required");
        if (code == null || !code.matches("^[A-Z][A-Z0-9_]{1,49}$")) {
            throw new IllegalArgumentException("A valid scheduler job or business code is required");
        }
    }
}
