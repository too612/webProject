package com.main.app.official.news.mission;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.official.news.mission.dto.MissionDto;
import com.main.app.official.news.mission.dto.MissionRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 선교지소식 서비스
 */
@Service
@RequiredArgsConstructor
public class MissionService {
    private final MissionMapper missionMapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<MissionDto> getInfo() {
        return missionMapper.getInfo(tenantDomains.requireCurrentScope());
    }

    /**
     * 등록·수정·삭제는 화면 계약만 유지한 미구현 상태다.
     * Mapper XML이 SELECT 1을 반환하므로 실제 저장 로직을 추가할 때 함께 구현한다.
     */
    @Transactional
    public void setCreate(MissionRequest request) {
        if (missionMapper.insertMission(request) != 1) {
            throw new IllegalStateException("선교지소식 등록에 실패했습니다.");
        }
    }

    @Transactional
    public void setUpdate(MissionRequest request) {
        if (missionMapper.updateMission(request) != 1) {
            throw new IllegalStateException("선교지소식 수정에 실패했습니다.");
        }
    }

    @Transactional
    public void delRemove(String id) {
        if (missionMapper.deleteMission(id) != 1) {
            throw new IllegalStateException("선교지소식 삭제에 실패했습니다.");
        }
    }
}
