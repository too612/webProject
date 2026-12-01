package com.main.app.official.training.cellgroup;

import com.main.app.official.training.cellgroup.dto.CellGroupDto;
import com.main.app.official.training.cellgroup.dto.CellGroupCategoryDto;
import com.main.app.official.training.cellgroup.dto.CellGroupGroupDto;
import com.main.app.official.training.cellgroup.dto.CellGroupMemberDto;
import com.main.app.official.training.cellgroup.dto.CellGroupRequest;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CellGroupMapper {

    CellGroupDto selectCellGroup(@Param("scope") TenantScope scope);

    List<CellGroupCategoryDto> selectCellCategories(@Param("tenantId") long tenantId,
            @Param("branchId") long branchId);

    List<CellGroupGroupDto> selectCellGroups(@Param("tenantId") long tenantId,
            @Param("branchId") long branchId);

    List<CellGroupMemberDto> selectCellMembers(@Param("tenantId") long tenantId,
            @Param("branchId") long branchId, @Param("deptCode") String deptCode);

    int insertCellGroup(CellGroupRequest request);

    int updateCellGroup(@Param("id") Long id, @Param("request") CellGroupRequest request);

    int deleteCellGroup(@Param("id") Long id);
}