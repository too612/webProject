package com.main.app.common.tenant;

import java.io.Serializable;

public record TenantScope(long tenantId, long branchId) implements Serializable {
    public TenantScope {
        if (tenantId <= 0 || branchId <= 0) {
            throw new IllegalArgumentException("Tenant and branch IDs must be positive");
        }
    }

    /** 단일 범위를 Mapper에 전달할 때 공통 접두어를 사용한다. */
    public long ctxTenantId() { return tenantId; }

    public long ctxBranchId() { return branchId; }
}
