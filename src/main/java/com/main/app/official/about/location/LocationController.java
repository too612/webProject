package com.main.app.official.about.location;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.about.location.dto.LocationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/official/about/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    /**
     * 오시는 길 정보를 조회해 표준 API 응답으로 반환한다.
     *
     * @return 위치 안내 정보
     */
    @GetMapping
    public ApiResponse<LocationDto> getInfo() {
        return ApiResponse.ok(locationService.getInfo());
    }
}