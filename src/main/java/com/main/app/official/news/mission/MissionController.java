package com.main.app.official.news.mission;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.news.mission.dto.MissionDto;
import com.main.app.official.news.mission.dto.MissionRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 선교지소식 API
 */
@RestController
@RequestMapping("/api/official/news/mission")
@RequiredArgsConstructor
public class MissionController {
    private final MissionService missionService;

    /**
     * 현재 요청 범위의 선교사 요약 목록을 조회한다.
     */
    @GetMapping("/getInfo")
    public ApiResponse<List<MissionDto>> getInfo() {
        return ApiResponse.ok(missionService.getInfo());
    }

    @PostMapping
    public ApiResponse<Void> setCreate(@RequestBody MissionRequest request) {
        missionService.setCreate(request);
        return ApiResponse.ok(null, "선교지소식을 등록했습니다.");
    }

    @PutMapping
    public ApiResponse<Void> setUpdate(@RequestBody MissionRequest request) {
        missionService.setUpdate(request);
        return ApiResponse.ok(null, "선교지소식을 수정했습니다.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delRemove(@PathVariable String id) {
        missionService.delRemove(id);
        return ApiResponse.ok(null, "선교지소식을 삭제했습니다.");
    }
}
