package com.main.app.common.scheduler;

import java.util.Objects;

import com.main.app.common.tenant.TenantScope;

public record ScopedSchedulerRegistrationKey(TenantScope scope, String jobCode) {
    public ScopedSchedulerRegistrationKey {
        Objects.requireNonNull(scope, "scope is required");
        if (jobCode == null || !jobCode.matches("^[A-Z][A-Z0-9_]{1,49}$")) {
            throw new IllegalArgumentException("A valid scheduler job code is required");
        }
    }
}
