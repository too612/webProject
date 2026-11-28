package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotIndexMapper.Item;
import com.main.app.common.tenant.TenantDomainService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotIndexService {
    private final ChatbotIndexMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<Item> getNotices() {
        return mapper.selectNotices(tenantDomains.requireCurrentScope());
    }

    @Transactional(readOnly = true)
    public List<Item> getBulletins() {
        return mapper.selectBulletins(tenantDomains.requireCurrentScope());
    }

    @Transactional(readOnly = true)
    public List<Item> getGalleries() {
        return mapper.selectGalleries(tenantDomains.requireCurrentScope());
    }
}
