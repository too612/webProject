package com.main.app.official.nextgen;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.nextgen.dto.NextgenDepartmentDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NextgenDepartmentMapper {
    NextgenDepartmentDto selectDepartment(@Param("scope") TenantScope scope,
            @Param("departmentName") String departmentName);
}
