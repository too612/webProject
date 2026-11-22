package com.main.app.official.news.eventcalendar;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.news.eventcalendar.dto.EventCalendarDto;
import com.main.app.official.news.eventcalendar.dto.EventCalendarRequest;
import com.main.app.official.news.eventcalendar.dto.EventCategoryDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/official/news/eventcalendar")
@RequiredArgsConstructor
public class EventCalendarController {

    private final EventCalendarService eventCalendarService;

    @GetMapping("/getList")
    public ApiResponse<List<EventCalendarDto>> getList() {
        return ApiResponse.ok(eventCalendarService.getList());
    }

    @GetMapping("/getCategoryList")
    public ApiResponse<List<EventCategoryDto>> getCategoryList() {
        return ApiResponse.ok(eventCalendarService.getCategoryList());
    }

    @PostMapping("/setCreate")
    public ApiResponse<Void> setCreate(@RequestBody EventCalendarRequest request, HttpServletRequest httpRequest) {
        eventCalendarService.setCreate(request, actor(httpRequest), httpRequest.getRemoteAddr());
        return ApiResponse.ok(null, "행사 일정을 등록했습니다.");
    }

    @PutMapping("/setUpdate/{eventKey}")
    public ApiResponse<Void> setUpdate(
            @PathVariable String eventKey,
            @RequestBody EventCalendarRequest request, HttpServletRequest httpRequest) {
        eventCalendarService.setUpdate(eventKey, request, actor(httpRequest), httpRequest.getRemoteAddr());
        return ApiResponse.ok(null, "행사 일정을 수정했습니다.");
    }

    @DeleteMapping("/delRemove/{eventKey}")
    public ApiResponse<Void> delRemove(@PathVariable String eventKey, HttpServletRequest request) {
        eventCalendarService.delRemove(eventKey, actor(request), request.getRemoteAddr());
        return ApiResponse.ok(null, "행사 일정을 삭제했습니다.");
    }

    private String actor(HttpServletRequest request) {
        if (request.getUserPrincipal() == null || request.getUserPrincipal().getName() == null
                || request.getUserPrincipal().getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return request.getUserPrincipal().getName();
    }
}
