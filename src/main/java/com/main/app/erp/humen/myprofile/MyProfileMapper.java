package com.main.app.erp.humen.myprofile;

import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.myprofile.dto.MyProfileDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MyProfileMapper {

    MyProfileDto.Profile selectProfileByUserId(@Param("tenant") TenantScope tenant, @Param("userId") String userId);

    String selectPersonKeyByUserId(@Param("tenant") TenantScope tenant, @Param("userId") String userId);

    List<MyProfileDto.Assignment> selectAssignments(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    List<MyProfileDto.Career> selectCareers(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    List<MyProfileDto.Education> selectEducations(@Param("tenant") TenantScope tenant, @Param("personKey") String personKey);

    int updateOwnContactInfo(@Param("tenant") TenantScope tenant, @Param("userId") String userId,
            @Param("contact") MyProfileDto.ContactUpdate contact);
}
