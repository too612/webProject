package com.main.app.official.news.mission;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.news.mission.dto.MissionDto;
import com.main.app.official.news.mission.dto.MissionRequest;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface MissionMapper {
    /**
     * 현재 요청 범위의 선교사 요약 목록을 조회한다.
     */
    List<MissionDto> getInfo(TenantScope scope);

    /** 등록·수정·삭제는 화면 계약만 유지한 미구현 SQL이다. */
    int insertMission(MissionRequest request);
    int updateMission(MissionRequest request);
    int deleteMission(String id);
}
