package com.main.app.common.tenant;

import java.io.Serializable;

public record TenantScope(long tenantId, long branchId) implements Serializable {
    public TenantScope {
        if (tenantId <= 0 || branchId <= 0) {
            throw new IllegalArgumentException("Tenant and branch IDs must be positive");
        }
    }
}
