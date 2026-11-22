package com.main.app.erp.humen.organization;

import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.organization.dto.OrganizationDto;
import com.main.app.erp.humen.organization.dto.OrganizationRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrganizationMapper {

    List<OrganizationDto.Reorg> selectReorgList(@Param("scope") TenantScope scope, @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    long countReorgList(@Param("scope") TenantScope scope, @Param("keyword") String keyword);

    int countReorgByDate(@Param("scope") TenantScope scope, @Param("reorgDt") String reorgDt);

    String nextDepartmentCode(@Param("scope") TenantScope scope);

    int nextSiblingSortOrder(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("parentDeptKey") String parentDeptKey);

    OrganizationDto.ReorgDetail selectReorg(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);

    String lockReorg(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);

    Long lockScope(@Param("scope") TenantScope scope);

    String selectActiveReorgKey(@Param("scope") TenantScope scope, @Param("baseDate") String baseDate);

    List<OrganizationDto.Department> selectDepartmentList(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);

    List<OrganizationDto.DepartmentHistory> selectDepartmentHistory(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey);

    String insertReorg(@Param("scope") TenantScope scope, @Param("request") OrganizationRequest.ReorgCreate request,
            @Param("regUser") String regUser, @Param("ip") String ip);

    int cloneDepartments(@Param("scope") TenantScope scope, @Param("sourceReorgKey") String sourceReorgKey,
            @Param("targetReorgKey") String targetReorgKey,
            @Param("regUser") String regUser, @Param("ip") String ip);

    int insertDepartment(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("request") OrganizationRequest.DepartmentCreate request,
            @Param("deptCd") String deptCd,
            @Param("deptLevel") int deptLevel,
            @Param("sortOrder") int sortOrder,
            @Param("regUser") String regUser, @Param("ip") String ip);

    int updateDepartment(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("request") OrganizationRequest.DepartmentUpdate request,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int updateDepartmentParent(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("parentDeptKey") String parentDeptKey,
            @Param("deptLevel") int deptLevel,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int updateDepartmentPlacement(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("parentDeptKey") String parentDeptKey,
            @Param("deptLevel") int deptLevel,
            @Param("sortOrder") int sortOrder,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int updateDepartmentSortOrder(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("sortOrder") int sortOrder,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int updateDescendantLevels(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("levelDelta") int levelDelta,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int countActiveChildren(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey);

    int deactivateDepartment(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("deptKey") String deptKey,
            @Param("updUser") String updUser, @Param("ip") String ip);

    int insertDepartmentHistory(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("orgDeptKey") String orgDeptKey,
            @Param("chgDeptKey") String chgDeptKey,
            @Param("orgDeptCd") String orgDeptCd,
            @Param("orgDeptLevel") int orgDeptLevel,
            @Param("chgDeptCd") String chgDeptCd,
            @Param("chgDeptLevel") int chgDeptLevel,
            @Param("changeTypeCd") String changeTypeCd,
            @Param("changeNote") String changeNote,
            @Param("regUser") String regUser, @Param("ip") String ip);

    int confirmReorg(@Param("scope") TenantScope scope, @Param("reorgKey") String reorgKey,
            @Param("updUser") String updUser, @Param("ip") String ip);
}
