package com.main.app.common.chatbot.provider;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.main.app.common.chatbot.provider.ChatbotPastorMapper.Profile;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotPastorService {

    private final ChatbotPastorMapper mapper;
    private final TenantDomainService tenantDomainService;

    /**
     * 현재 요청 범위에서 챗봇에 필요한 프로필만 조회한다.
     * @return 목회자 정보, 등록된 프로필이 없으면 null
     */
    @Transactional(readOnly = true)
    public Profile getInfo() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("담임목사 정보를 요청한 HTTP 범위를 확인할 수 없습니다.");
        }
        TenantScope scope = tenantDomainService.requireRequestScope(attributes.getRequest());
        return mapper.selectProfile(scope);
    }
}
