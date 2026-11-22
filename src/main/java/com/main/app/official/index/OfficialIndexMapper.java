package com.main.app.official.index;

import com.main.app.official.index.dto.OfficialIndexDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface OfficialIndexMapper {
    List<OfficialIndexDto.Item> selectRecentAnnouncements(@Param("scope") TenantScope scope);
    List<OfficialIndexDto.BannerItem> selectSlideBanners(@Param("scope") TenantScope scope);
    List<OfficialIndexDto.BannerItem> selectPopupBanners(@Param("scope") TenantScope scope);
    List<OfficialIndexDto.Item> selectRecentBulletins(@Param("scope") TenantScope scope);
    List<OfficialIndexDto.GalleryItem> selectRecentGalleries(@Param("scope") TenantScope scope);
}