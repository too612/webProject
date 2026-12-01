package com.main.app.official.index;

import com.main.app.official.index.dto.OfficialIndexDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공식 홈 화면 조회 서비스
 */
@Service
@RequiredArgsConstructor
public class OfficialIndexService {
    private final OfficialIndexMapper officialIndexMapper;
    private final TenantDomainService tenantDomains;

    /**
     * 화면 섹션별 목록을 한 번 확인한 요청 범위로 조회해 묶는다.
     */
    @Transactional(readOnly = true)
    public OfficialIndexDto getInfo() {
        OfficialIndexDto dto = new OfficialIndexDto();
        TenantScope scope = tenantDomains.requireCurrentScope();
        dto.setRecentAnnouncements(officialIndexMapper.selectRecentAnnouncements(scope));
        dto.setSlideBanners(officialIndexMapper.selectSlideBanners(scope));
        dto.setPopupBanners(officialIndexMapper.selectPopupBanners(scope));
        dto.setRecentBulletins(officialIndexMapper.selectRecentBulletins(scope));
        dto.setRecentGalleries(officialIndexMapper.selectRecentGalleries(scope));
        return dto;
    }
}
