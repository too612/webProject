package com.main.app.common.corp;

import com.main.app.common.corp.dto.CorpDto;
import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.common.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/common/corp")
@RequiredArgsConstructor
public class CorpController {

    private final CorpService corpService;
    private final TenantDomainService tenantDomainService;

    @GetMapping("/getInfo")
    public ApiResponse<CorpDto> getInfo(HttpServletRequest request) {
        String sessIp = ClientIpUtil.resolveClientIp(request);
        TenantScope scope = tenantDomainService.requireRequestScope(request);
        return ApiResponse.ok(corpService.getInfo(scope, sessIp));
    }
}