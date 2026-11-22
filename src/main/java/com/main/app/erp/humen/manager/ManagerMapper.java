package com.main.app.erp.humen.manager;

import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.manager.dto.ManagerDto;
import com.main.app.erp.humen.manager.dto.ManagerRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ManagerMapper {

    List<ManagerDto.Person> selectPersonList(@Param("tenant") TenantScope tenant, @Param("condition") ManagerDto.SearchCondition condition);

    long countPersonList(@Param("tenant") TenantScope tenant, @Param("condition") ManagerDto.SearchCondition condition);

    List<ManagerDto.CodeOption> selectCodeOptions(@Param("tenant") TenantScope tenant, @Param("parentCode") String parentCode);

    List<ManagerDto.CodeOption> selectDepartmentOptions(@Param("tenant") TenantScope tenant);

    ManagerDto.PersonDetail selectPersonDetail(@Param("tenant") TenantScope tenant, @Param("employeeNo") String employeeNo);

    List<ManagerDto.Career> selectCareerList(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    List<ManagerDto.Assignment> selectAssignmentList(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    int countByEmployeeNo(@Param("tenant") TenantScope tenant, @Param("employeeNo") String employeeNo);

    int insertPerson(@Param("tenant") TenantScope tenant, @Param("person") ManagerRequest person, @Param("regUser") String regUser);

    String selectEmployeeNoForUpdate(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    int updateBasicInfo(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey,
            @Param("person") ManagerDto.BasicInfoUpdate person, @Param("audit") ManagerDto.Audit audit);

    int updateProfilePhoto(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey,
            @Param("profilePhotoUrl") String profilePhotoUrl, @Param("audit") ManagerDto.Audit audit);
}
