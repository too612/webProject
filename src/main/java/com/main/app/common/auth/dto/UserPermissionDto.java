package com.main.app.common.auth.dto;

import lombok.Data;

@Data
public class UserPermissionDto {
    private String programId;
    private String programName;
    private String actionCode;
}
