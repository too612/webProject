package com.main.app.official.index;

import com.main.app.official.index.dto.OfficialIndexDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OfficialIndexService {
    private final OfficialIndexMapper officialIndexMapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public OfficialIndexDto getIndexData() {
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