package com.main.app.official.about.history;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.official.about.history.dto.HistoryDto;
import com.main.app.official.about.history.dto.HistoryRequest;

/** 연혁 API 입력과 표준 응답을 HistoryService에 연결한다. */
@RestController
@RequestMapping("/api/official/about/history")
@RequiredArgsConstructor
public class HistoryController {

    private final HistoryService historyService;
    private final TenantDomainService tenantDomainService;

    /** 현재 요청 사업장의 공개 연혁을 조회한다. */
    @GetMapping("/getInfo")
    public ApiResponse<HistoryDto> getInfo(HttpServletRequest servletRequest) {
        return ApiResponse.ok(
                historyService.getHistory(tenantDomainService.requireRequestScope(servletRequest)));
    }

    /** 인증된 사용자를 작업자로 기록해 연혁을 등록한다. */
    @PostMapping("/setCreate")
    public ApiResponse<Void> setCreate(HttpServletRequest servletRequest, @RequestBody HistoryRequest request) {
        historyService.setCreate(
                tenantDomainService.requireRequestScope(servletRequest),
                request,
                requireActor(servletRequest),
                servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 등록했습니다.");
    }

    /** 인증된 사용자를 작업자로 기록해 연혁을 수정한다. */
    @PutMapping("/setUpdate")
    public ApiResponse<Void> setUpdate(HttpServletRequest servletRequest, @RequestBody HistoryRequest request) {
        historyService.setUpdate(
                tenantDomainService.requireRequestScope(servletRequest),
                request,
                requireActor(servletRequest),
                servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 수정했습니다.");
    }

    /** 현재 요청 사업장의 연혁을 소프트 삭제한다. */
    @DeleteMapping("/delRemove")
    public ApiResponse<Void> delRemove(HttpServletRequest servletRequest) {
        historyService.delRemove(
                tenantDomainService.requireRequestScope(servletRequest),
                requireActor(servletRequest),
                servletRequest.getRemoteAddr());
        return ApiResponse.ok(null, "연혁 정보를 삭제했습니다.");
    }

    /** 세션에서 작업자를 확인하며 클라이언트가 보낸 감사값은 사용하지 않는다. */
    private String requireActor(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute("userId") instanceof String userId) || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return userId;
    }
}
