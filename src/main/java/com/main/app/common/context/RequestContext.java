package com.main.app.common.context;

import com.main.app.common.tenant.TenantScope;

public record RequestContext(TenantScope scope, String actorId, String clientIp, String employeeNo) {
    @Override
    public String toString() {
        return "RequestContext";
    }
}
