package com.main.app.erp.humen.personnelmove.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ScopedAssignmentDto extends PersonnelMoveDto.Assignment {
    private String departmentKey;
}
