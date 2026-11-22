package com.main.app.common.chatbot;

import com.main.app.common.chatbot.dto.ChatbotKnowledgeDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChatbotMapper {

    List<ChatbotKnowledgeDto> selectEnabledKnowledge(@Param("scope") TenantScope scope);
}
