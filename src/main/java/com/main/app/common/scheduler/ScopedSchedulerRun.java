package com.main.app.common.scheduler;

import java.util.Objects;
import java.util.UUID;

import com.main.app.common.tenant.TenantScope;

public record ScopedSchedulerRun(TenantScope scope, String jobCode, String token) {
    public ScopedSchedulerRun {
        Objects.requireNonNull(scope, "scope is required");
        if (jobCode == null || !jobCode.matches("^[A-Z][A-Z0-9_]{1,49}$")) {
            throw new IllegalArgumentException("A valid job code is required");
        }
        if (token == null || !token.matches("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")) {
            throw new IllegalArgumentException("A canonical UUID run token is required");
        }
    }

    public static ScopedSchedulerRun create(TenantScope scope, String jobCode) {
        return new ScopedSchedulerRun(scope, jobCode, UUID.randomUUID().toString());
    }
}
