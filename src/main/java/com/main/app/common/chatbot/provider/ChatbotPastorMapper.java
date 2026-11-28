package com.main.app.common.chatbot.provider;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;

import lombok.Data;

@Mapper
public interface ChatbotPastorMapper {

    /**
     * 확인된 기관·사업장에서 챗봇 답변에 필요한 목회자 정보를 조회한다.
     * @param scope 현재 기관·사업장 범위
     * @return 조회 결과, 등록된 프로필이 없으면 null
     */
    Profile selectProfile(TenantScope scope);

    @Data
    class Profile {
        private Long tenantId;
        private Long branchId;
        private String chiefName;
        private String introduction;
    }
}
