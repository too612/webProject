package com.main.app.common.chatbot.provider;

import com.main.app.common.chatbot.ChatbotTextUtil;
import com.main.app.common.chatbot.ChatbotDataProvider;
import com.main.app.common.corp.CorpService;
import com.main.app.common.corp.dto.CorpDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class CorpInfoProvider implements ChatbotDataProvider {

    private final CorpService corpService;
    private final TenantDomainService tenantDomainService;

    @Override
    public String intentCode() {
        return "LOCATION";
    }

    @Override
    public Map<String, String> resolve(String message) {
        Map<String, String> slots = new LinkedHashMap<>();
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException("기관 정보를 요청한 HTTP 범위를 확인할 수 없습니다.");
        }
        HttpServletRequest request = attributes.getRequest();
        TenantScope scope = tenantDomainService.requireRequestScope(request);
        CorpDto corp = corpService.getInfo(scope, null);
        if (corp == null) {
            slots.put("address", "등록된 주소 정보가 없습니다.");
            slots.put("phone", "등록된 연락처 정보가 없습니다.");
            return slots;
        }
        slots.put("address", joinAddress(corp.getAddressLine1(), corp.getAddressLine2()));
        slots.put("phone", ChatbotTextUtil.isMissingValue(corp.getPhoneNumber())
                ? "등록된 연락처 정보가 없습니다." : corp.getPhoneNumber());
        return slots;
    }

    private String joinAddress(String line1, String line2) {
        StringBuilder sb = new StringBuilder();
        if (!ChatbotTextUtil.isMissingValue(line1)) {
            sb.append(line1);
        }
        if (!ChatbotTextUtil.isMissingValue(line2)) {
            if (!sb.isEmpty()) {
                sb.append(" ");
            }
            sb.append(line2);
        }
        return !sb.isEmpty() ? sb.toString() : "등록된 주소 정보가 없습니다.";
    }
}
