package com.main.app.official.index;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.index.dto.OfficialIndexDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공식 홈 화면 조회 API
 */
@RestController
@RequestMapping("/api/official/index")
@RequiredArgsConstructor
public class OfficialIndexController {

    private final OfficialIndexService officialIndexService;

    /**
     * 현재 요청 범위의 공지, 배너, 주보, 앨범 요약을 조회한다.
     */
    @GetMapping
    public ApiResponse<OfficialIndexDto> getInfo() {
        return ApiResponse.ok(officialIndexService.getInfo());
    }
}
