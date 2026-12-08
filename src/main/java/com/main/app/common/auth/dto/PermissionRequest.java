package com.main.app.common.auth.dto;

public final class PermissionRequest {
    private PermissionRequest() {}

    public record Program(String programName, String categoryCode, String routePath,
            int sortOrder, Boolean active, String description, String reason) {}

    public record Role(String roleName, String parentRoleId, int sortOrder, Boolean active,
            Boolean permissionAdmin, Boolean assignChildren, String description, String reason) {}

    public record ProgramAction(String actionName, Boolean active, String reason) {}

    public record Grant(Boolean allowed, String reason) {}

    public record Assignment(Boolean active, String reason) {}
}
