package com.main.app.official.index;

import com.main.app.official.index.dto.OfficialIndexDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

@Mapper
public interface OfficialIndexMapper {
    /** 홈 상단 공지 목록 */
    List<OfficialIndexDto.Item> selectRecentAnnouncements(TenantScope scope);

    /** 홈 상단 슬라이드 배너 목록 */
    List<OfficialIndexDto.BannerItem> selectSlideBanners(TenantScope scope);

    /** 홈 팝업 배너 목록 */
    List<OfficialIndexDto.BannerItem> selectPopupBanners(TenantScope scope);

    /** 최근 주보 목록 */
    List<OfficialIndexDto.Item> selectRecentBulletins(TenantScope scope);

    /** 최근 앨범 목록 */
    List<OfficialIndexDto.GalleryItem> selectRecentGalleries(TenantScope scope);
}
