package com.main.app.official.worship.time;

import com.main.app.official.worship.time.dto.TimeDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TimeMapper {

    List<TimeDto> selectTimeItems(@Param("scope") TenantScope scope);

    Long lockScope(@Param("scope") TenantScope scope);

    int deleteAllItems(@Param("scope") TenantScope scope, @Param("actor") String actor, @Param("ip") String ip);

    int insertItem(@Param("scope") TenantScope scope, @Param("item") TimeDto item,
            @Param("actor") String actor, @Param("ip") String ip);
}
