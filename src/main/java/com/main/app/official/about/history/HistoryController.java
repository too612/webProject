package com.main.app.official.about.history;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.main.app.official.about.history.dto.HistoryDto;
import com.main.app.official.about.history.dto.HistoryRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/official/about/history")
@RequiredArgsConstructor
public class HistoryController {

    private final HistoryService historyService;
    private final TenantDomainService tenantDomainService;

    @GetMapping("/getInfo")
    public ApiResponse<HistoryDto> getInfo(HttpServletRequest servletRequest) {
        return ApiResponse.ok(historyService.getHistory(
                tenantDomainService.requireRequestScope(servletRequest)));
    }

    @PostMapping("/setCreate")
    public ApiResponse<Void> setCreate(HttpServletRequest servletRequest, @RequestBody HistoryRequest request) {
        historyService.setCreate(tenantDomainService.requireRequestScope(servletRequest),
                request, actor(servletRequest), servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 등록했습니다.");
    }

    @PutMapping("/setUpdate")
    public ApiResponse<Void> setUpdate(HttpServletRequest servletRequest, @RequestBody HistoryRequest request) {
        historyService.setUpdate(tenantDomainService.requireRequestScope(servletRequest),
                request, actor(servletRequest), servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 수정했습니다.");
    }

    @DeleteMapping("/delRemove")
    public ApiResponse<Void> delRemove(HttpServletRequest servletRequest) {
        historyService.delRemove(tenantDomainService.requireRequestScope(servletRequest),
                actor(servletRequest), servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 삭제했습니다.");
    }

    private String actor(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute("userId") instanceof String userId) || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return userId;
    }
}
