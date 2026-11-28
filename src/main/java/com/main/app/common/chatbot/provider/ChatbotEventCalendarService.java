package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotEventCalendarMapper.Event;
import com.main.app.common.tenant.TenantDomainService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotEventCalendarService {
    private final ChatbotEventCalendarMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<Event> getList() {
        return mapper.selectEvents(tenantDomains.requireCurrentScope());
    }
}
