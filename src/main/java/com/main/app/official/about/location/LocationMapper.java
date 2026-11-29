package com.main.app.official.about.location;

import com.main.app.official.about.location.dto.LocationDto;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LocationMapper {

    /** 고정 위치와 교통 안내를 조회한다. */
    LocationDto selectLocationInfo();
}