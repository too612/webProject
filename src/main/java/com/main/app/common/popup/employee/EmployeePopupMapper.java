package com.main.app.common.popup.employee;

import com.main.app.common.popup.employee.dto.EmployeePopupDto;
import com.main.app.common.tenant.TenantScope;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EmployeePopupMapper {
    EmployeePopupDto.Reorganization selectReorganization(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);
    List<EmployeePopupDto.Department> selectDepartments(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);
    List<EmployeePopupDto.CodeOption> selectCodes(@Param("scope") TenantScope scope, @Param("parentCode") String parentCode);
    List<EmployeePopupDto.Employee> selectEmployees(@Param("scope") TenantScope scope, @Param("query") EmployeePopupDto.Query query);
    long countEmployees(@Param("scope") TenantScope scope, @Param("query") EmployeePopupDto.Query query);
}
