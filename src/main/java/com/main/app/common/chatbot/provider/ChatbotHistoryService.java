package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.main.app.common.chatbot.provider.ChatbotHistoryMapper.HistoryRow;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotHistoryService {
    private final ChatbotHistoryMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<HistoryRow> getHistory() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("연혁을 요청한 HTTP 범위를 확인할 수 없습니다.");
        }
        TenantScope scope = tenantDomains.requireRequestScope(attributes.getRequest());
        return mapper.selectHistory(scope);
    }
}
