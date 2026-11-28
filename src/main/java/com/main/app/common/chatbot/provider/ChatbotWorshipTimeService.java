package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotWorshipTimeMapper.Item;
import com.main.app.common.tenant.TenantDomainService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotWorshipTimeService {
    private final ChatbotWorshipTimeMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<Item> getTimeItems() {
        return mapper.selectItems(tenantDomains.requireCurrentScope());
    }
}
