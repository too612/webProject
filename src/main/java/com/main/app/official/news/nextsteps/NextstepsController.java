package com.main.app.official.news.nextsteps;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.news.nextsteps.dto.NextstepsDto;
import com.main.app.official.news.nextsteps.dto.NextstepsRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController("newsNextstepsController")
@RequestMapping("/api/official/news/nextsteps")
@RequiredArgsConstructor
public class NextstepsController {
    private final NextstepsService nextstepsService;

    @GetMapping
    public ApiResponse<NextstepsDto> getInfo() { return ApiResponse.ok(nextstepsService.getInfo()); }

    @PostMapping
    public ApiResponse<Void> setCreate(@RequestBody NextstepsRequest request) {
        nextstepsService.setCreate(request);
        return ApiResponse.ok(null, "새가족안내를 등록했습니다.");
    }

    @PutMapping
    public ApiResponse<Void> setUpdate(@RequestBody NextstepsRequest request) {
        nextstepsService.setUpdate(request);
        return ApiResponse.ok(null, "새가족안내를 수정했습니다.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delRemove(@PathVariable String id) {
        nextstepsService.delRemove(id);
        return ApiResponse.ok(null, "새가족안내를 삭제했습니다.");
    }
}