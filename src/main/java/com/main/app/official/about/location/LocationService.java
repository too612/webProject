package com.main.app.official.about.location;

import com.main.app.official.about.location.dto.LocationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("officialAboutLocationService")
@RequiredArgsConstructor
public class LocationService {

    private final LocationMapper locationMapper;

    /**
     * 현재 등록된 오시는 길 정보를 조회한다.
     *
     * @return 위치 안내 정보
     */
    @Transactional(readOnly = true)
    public LocationDto getInfo() {
        return locationMapper.selectLocationInfo();
    }
}