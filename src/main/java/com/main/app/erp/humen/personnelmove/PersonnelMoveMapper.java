package com.main.app.erp.humen.personnelmove;

import com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.*;
import com.main.app.common.tenant.TenantScope;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PersonnelMoveMapper {
    List<Assignment> selectPersonnelMoveList(@Param("tenant") TenantScope tenant, @Param("query") ListQuery query);
    long countPersonnelMoveList(@Param("tenant") TenantScope tenant, @Param("query") ListQuery query);
    Assignment selectAssignment(@Param("tenant") TenantScope tenant, @Param("key") String key, @Param("today") LocalDate today);
    Person lockPerson(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);
    Person lockConcurrent(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey, @Param("concurrentKey") String concurrentKey);
    List<Assignment> selectTargetAssignments(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey, @Param("concurrentKey") String concurrentKey);
    int insertAssignment(@Param("tenant") TenantScope tenant, @Param("row") Assignment row, @Param("audit") Audit audit);
    int updateAssignment(@Param("tenant") TenantScope tenant, @Param("row") Assignment row, @Param("audit") Audit audit);
    int deleteAssignment(@Param("tenant") TenantScope tenant, @Param("key") String key, @Param("version") long version,
            @Param("reason") String reason, @Param("audit") Audit audit);
    List<String> selectDepartmentKeys(@Param("tenant") TenantScope tenant, @Param("deptCd") String deptCd,
            @Param("date") LocalDate date);
    boolean codeExists(@Param("tenant") TenantScope tenant, @Param("code") String code, @Param("category") String category);
    boolean countryExists(@Param("tenant") TenantScope tenant, @Param("countryCode") String countryCode);
    List<CodeOption> selectCodeOptions(@Param("tenant") TenantScope tenant, @Param("category") String category);
    List<Person> selectEmployees(@Param("tenant") TenantScope tenant, @Param("keyword") String keyword, @Param("offset") long offset, @Param("limit") int limit);
    long countEmployees(@Param("tenant") TenantScope tenant, @Param("keyword") String keyword);
    List<Person> selectConcurrent(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);
    int advanceConcurrentNumber(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);
    int insertConcurrent(@Param("tenant") TenantScope tenant, @Param("row") Person row, @Param("audit") Audit audit);
    int applyMain(@Param("tenant") TenantScope tenant, @Param("row") Assignment row, @Param("audit") Audit audit);
    int applyConcurrent(@Param("tenant") TenantScope tenant, @Param("row") Assignment row, @Param("audit") Audit audit);
    List<SyncTarget> selectSyncTargets();
}
