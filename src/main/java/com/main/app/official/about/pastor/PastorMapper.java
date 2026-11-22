package com.main.app.official.about.pastor;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorRequest;

@Mapper
public interface PastorMapper {

    /**
     * 목회자 프로필 조회 (단건)
     */
    PastorDto selectProfile(@Param("scope") TenantScope scope);

    /**
     * 목회자 프로필 등록
     * 
     * 사업장 프로필을 등록하거나 기존 범위 행을 갱신한다.
     */
    int insertProfile(@Param("scope") TenantScope scope, @Param("request") PastorRequest request,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 목회자 프로필 수정
     */
    int updateProfile(@Param("scope") TenantScope scope, @Param("request") PastorRequest request,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 목회자 프로필 소프트 삭제
     */
    int softDeleteProfile(@Param("scope") TenantScope scope, @Param("actor") String actor,
            @Param("ip") String ip);
}