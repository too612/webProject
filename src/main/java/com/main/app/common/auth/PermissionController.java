package com.main.app.common.auth;

import com.main.app.common.auth.dto.PermissionRequest;
import com.main.app.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/permissions")
@RequiredArgsConstructor
public class PermissionController {
    private final PermissionService permissionService;

    @GetMapping("/programs/{programId}")
    public ApiResponse<Map<String, Object>> getInfo(@PathVariable String programId) {
        return ApiResponse.ok(permissionService.getProgramPermission(programId));
    }

    @GetMapping("/catalog/{kind}")
    public ApiResponse<List<Map<String, Object>>> getCatalog(@PathVariable String kind) {
        return ApiResponse.ok(permissionService.getCatalog(kind));
    }

    @GetMapping("/assignable-roles")
    public ApiResponse<List<Map<String, Object>>> getAssignableRoles() {
        return ApiResponse.ok(permissionService.getAssignableRoles());
    }

    @GetMapping("/history")
    public ApiResponse<List<Map<String, Object>>> getHistory(@RequestParam(required = false) Long beforeId,
            @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.ok(permissionService.getHistory(beforeId, limit));
    }

    @PutMapping("/programs/{programId}")
    public ApiResponse<Void> setProgram(@PathVariable String programId, @RequestBody PermissionRequest.Program request) {
        permissionService.setProgram(programId, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/roles/{roleId}")
    public ApiResponse<Void> setRole(@PathVariable String roleId, @RequestBody PermissionRequest.Role request) {
        permissionService.setRole(roleId, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/programs/{programId}/actions/{actionCode}")
    public ApiResponse<Void> setProgramAction(@PathVariable String programId, @PathVariable String actionCode,
            @RequestBody PermissionRequest.ProgramAction request) {
        permissionService.setProgramAction(programId, actionCode, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/roles/{roleId}/programs/{programId}/actions/{actionCode}")
    public ApiResponse<Void> setRoleAction(@PathVariable String roleId, @PathVariable String programId,
            @PathVariable String actionCode, @RequestBody PermissionRequest.Grant request) {
        permissionService.setRoleAction(roleId, programId, actionCode, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/users/{userId}/programs/{programId}/actions/{actionCode}")
    public ApiResponse<Void> setUserAction(@PathVariable String userId, @PathVariable String programId,
            @PathVariable String actionCode, @RequestBody PermissionRequest.Grant request) {
        permissionService.setUserAction(userId, programId, actionCode, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/users/{userId}/roles/{roleId}")
    public ApiResponse<Void> setUserRole(@PathVariable String userId, @PathVariable String roleId,
            @RequestBody PermissionRequest.Assignment request) {
        permissionService.setUserRole(userId, roleId, request);
        return ApiResponse.ok(null);
    }
}
