package com.main.app.official.worship.time;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.worship.time.dto.TimeDto;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/official/worship/time")
public class TimeController {

    private final TimeService timeService;

    public TimeController(TimeService timeService) {
        this.timeService = timeService;
    }

    @GetMapping("/getInfo")
    public ApiResponse<List<TimeDto>> getTimeItems() {
        return ApiResponse.ok(timeService.getTimeItems());
    }

    @PostMapping("/setCreate")
    public ApiResponse<Void> setCreate(@RequestBody List<TimeDto> items, HttpServletRequest request) {
        timeService.setCreate(items, actor(request), request.getRemoteAddr());
        return ApiResponse.ok(null, "예배시간 정보를 등록했습니다.");
    }

    @PutMapping("/setUpdate")
    public ApiResponse<Void> setUpdate(@RequestBody List<TimeDto> items, HttpServletRequest request) {
        timeService.setUpdate(items, actor(request), request.getRemoteAddr());
        return ApiResponse.ok(null, "예배시간 정보를 수정했습니다.");
    }

    @DeleteMapping("/delRemove")
    public ApiResponse<Void> delRemove(HttpServletRequest request) {
        timeService.delRemove(actor(request), request.getRemoteAddr());
        return ApiResponse.ok(null, "예배시간 정보를 삭제했습니다.");
    }

    private String actor(HttpServletRequest request) {
        if (request.getUserPrincipal() == null || request.getUserPrincipal().getName() == null
                || request.getUserPrincipal().getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return request.getUserPrincipal().getName();
    }
}

