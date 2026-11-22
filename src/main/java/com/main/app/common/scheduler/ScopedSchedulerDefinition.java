package com.main.app.common.scheduler;

import java.time.OffsetDateTime;

import com.main.app.common.tenant.TenantScope;

public class ScopedSchedulerDefinition {
    private long tenantId;
    private long branchId;
    private String jobCode;
    private String cronExpression;
    private String zoneId;
    private Boolean enabled;
    private Boolean runOnStartup;
    private Boolean catchupEnabled;
    private OffsetDateTime lastSuccessAt;

    public long getTenantId() { return tenantId; }
    public void setTenantId(long tenantId) { this.tenantId = tenantId; }
    public long getBranchId() { return branchId; }
    public void setBranchId(long branchId) { this.branchId = branchId; }
    public String getJobCode() { return jobCode; }
    public void setJobCode(String jobCode) { this.jobCode = jobCode; }
    public String getCronExpression() { return cronExpression; }
    public void setCronExpression(String cronExpression) { this.cronExpression = cronExpression; }
    public String getZoneId() { return zoneId; }
    public void setZoneId(String zoneId) { this.zoneId = zoneId; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Boolean getRunOnStartup() { return runOnStartup; }
    public void setRunOnStartup(Boolean runOnStartup) { this.runOnStartup = runOnStartup; }
    public Boolean getCatchupEnabled() { return catchupEnabled; }
    public void setCatchupEnabled(Boolean catchupEnabled) { this.catchupEnabled = catchupEnabled; }
    public OffsetDateTime getLastSuccessAt() { return lastSuccessAt; }
    public void setLastSuccessAt(OffsetDateTime lastSuccessAt) { this.lastSuccessAt = lastSuccessAt; }

    public TenantScope scope() {
        return new TenantScope(tenantId, branchId);
    }

    public ScopedSchedulerRegistrationKey registrationKey() {
        return new ScopedSchedulerRegistrationKey(scope(), jobCode);
    }
}
