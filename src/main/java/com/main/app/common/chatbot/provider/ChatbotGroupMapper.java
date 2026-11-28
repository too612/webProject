package com.main.app.common.chatbot.provider;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotGroupMapper {
    List<Group> selectCellGroups(TenantScope scope);
    List<Group> selectServiceGroups(TenantScope scope);

    @Data
    class Group {
        private String deptCode;
        private String title;
        private String description;
        private String meetingInfo;
        private String leaderName;
    }
}
