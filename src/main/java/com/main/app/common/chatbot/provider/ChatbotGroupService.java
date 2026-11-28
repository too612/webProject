package com.main.app.common.chatbot.provider;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotGroupMapper.Group;
import com.main.app.common.tenant.TenantDomainService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotGroupService {
    private final ChatbotGroupMapper mapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<Group> getCellGroups() {
        return mapper.selectCellGroups(tenantDomains.requireCurrentScope());
    }

    @Transactional(readOnly = true)
    public List<Group> getServiceGroups() {
        return mapper.selectServiceGroups(tenantDomains.requireCurrentScope());
    }
}
