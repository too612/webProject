package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotSermonMapper.Search;
import com.main.app.common.chatbot.provider.ChatbotSermonMapper.Sermon;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotSermonService {
    private final ChatbotSermonMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<Sermon> getList(String keyword) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        return mapper.selectSermons(new Search(scope.tenantId(), scope.branchId(), keyword));
    }
}
