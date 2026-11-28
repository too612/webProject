package com.main.app.official.about.pastor;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorDto.DeleteCommand;
import com.main.app.official.about.pastor.dto.PastorDto.SaveCommand;

@Mapper
public interface PastorMapper {

    /**
     * 목회자 프로필 조회 (단건)
     */
    PastorDto selectProfile(TenantScope scope);

    /**
     * 목회자 프로필 등록
     * 
     * 기존 기관 행에 프로필을 등록한다. 삭제 후 재등록할 때 기관 정보는 보존한다.
     * @param command Service가 구성한 프로필과 서버 컨텍스트
     */
    int insertProfile(SaveCommand command);

    /**
     * 목회자 프로필 수정
     * @param command Service가 구성한 프로필과 서버 컨텍스트
     */
    int updateProfile(SaveCommand command);

    /**
     * 목회자 프로필 소프트 삭제
     * @param command Service가 구성한 삭제 범위와 감사정보
     */
    int softDeleteProfile(DeleteCommand command);
}