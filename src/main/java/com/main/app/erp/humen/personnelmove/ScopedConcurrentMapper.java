package com.main.app.erp.humen.personnelmove;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.Person;

@Mapper
public interface ScopedConcurrentMapper {
    Person lockEmployee(@Param("scope") TenantScope scope, @Param("personKey") String personKey);

    int advanceConcurrentNumber(@Param("scope") TenantScope scope, @Param("personKey") String personKey,
            @Param("expectedNumber") long expectedNumber, @Param("actor") String actor, @Param("ip") String ip);

    List<Person> selectConcurrent(@Param("scope") TenantScope scope, @Param("personKey") String personKey);

    Person lockConcurrent(@Param("scope") TenantScope scope, @Param("personKey") String personKey,
            @Param("concurrentKey") String concurrentKey);

    int insertConcurrent(@Param("scope") TenantScope scope, @Param("row") Person row,
            @Param("actor") String actor, @Param("ip") String ip);

    int deleteConcurrent(@Param("scope") TenantScope scope, @Param("personKey") String personKey,
            @Param("concurrentKey") String concurrentKey, @Param("actor") String actor, @Param("ip") String ip);
}
