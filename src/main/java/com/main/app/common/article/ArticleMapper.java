package com.main.app.common.article;

import com.main.app.common.article.dto.ArticleDto;
import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface ArticleMapper {

    // ============================================================
    // 기존 CRUD
    // ============================================================
    List<ArticleDto> selectList(Map<String, Object> params);
    long countList(Map<String, Object> params);
    ArticleDto selectById(@Param("scope") TenantScope scope, @Param("articleId") Long articleId);
    void updateViewCount(@Param("scope") TenantScope scope, @Param("articleId") Long articleId);
    void insert(@Param("scope") TenantScope scope, @Param("request") ArticleRequest request,
                @Param("actor") String actor, @Param("ip") String ip);
    void update(@Param("scope") TenantScope scope, @Param("request") ArticleRequest request,
                @Param("actor") String actor, @Param("ip") String ip);
    void updateReplyOrder(Map<String, Object> params);
    void updateGroupId(@Param("scope") TenantScope scope, @Param("articleId") Long articleId);
    void softDelete(@Param("scope") TenantScope scope, @Param("articleId") Long articleId,
                    @Param("actor") String actor, @Param("ip") String ip);

    // ============================================================
    // 이전/다음글
    // ============================================================
    Long selectPrevId(@Param("scope") TenantScope scope, @Param("articleId") Long articleId,
                      @Param("menuKey") String menuKey,
                      @Param("templateCode") String templateCode,
                      @Param("sortField") String sortField,
                      @Param("sortOrder") String sortOrder);

    Long selectNextId(@Param("scope") TenantScope scope, @Param("articleId") Long articleId,
                      @Param("menuKey") String menuKey,
                      @Param("templateCode") String templateCode,
                      @Param("sortField") String sortField,
                      @Param("sortOrder") String sortOrder);

    // ============================================================
    // 배너/슬라이드
    // ============================================================
    List<ArticleDto> selectBanners(Map<String, Object> params);
    void updateOrderNo(@Param("scope") TenantScope scope, @Param("articleId") Long articleId,
                       @Param("orderNo") int orderNo, @Param("actor") String actor, @Param("ip") String ip);

    // ★ 썸네일 업데이트 (추가)
    void updateThumbnail(@Param("scope") TenantScope scope, @Param("articleId") Long articleId,
                         @Param("fileId") Long fileId, @Param("actor") String actor, @Param("ip") String ip);
}