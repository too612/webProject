package com.main.app.official.about.contribution;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.about.contribution.dto.ContributionDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/official/about/contribution")
@RequiredArgsConstructor
public class ContributionController {

    private final ContributionService contributionService;

    /**
     * 헌금 안내를 조회해 표준 API 응답으로 반환한다.
     *
     * @return 헌금 안내와 계정·작성 규칙 목록
     */
    @GetMapping
    public ApiResponse<ContributionDto> getInfo() {
        return ApiResponse.ok(contributionService.getInfo());
    }
}
