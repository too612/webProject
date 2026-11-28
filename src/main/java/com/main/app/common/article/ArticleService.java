package com.main.app.common.article;

import com.main.app.common.article.dto.ArticleDto;
import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.article.dto.PrevNextDto;
import com.main.app.common.article.strategy.BoardTemplateStrategy;
import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.AttachmentFilePolicy;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.comment.CommentService;
import com.main.app.common.auth.UserService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ArticleService {

    private static final Set<String> SORT_FIELDS = Set.of(
            "post_id", "title", "created_at", "updated_at", "order_no", "view_count", "sermon_date");
    private static final Map<String, Integer> ATTACHMENT_LIMITS = Map.ofEntries(
            Map.entry("DEFAULT", 5),
            Map.entry("SERMON", 5),
            Map.entry("MEMBER_NEWS", 5),
            Map.entry("PINNABLE", 3),
            Map.entry("GALLERY", 10),
            Map.entry("MISSION_GALLERY", 10),
            Map.entry("SCHOOL_GALLERY", 10),
            Map.entry("YOUTH_GALLERY", 10),
            Map.entry("SINGLE_IMAGE", 1),
            Map.entry("POPUP", 1),
            Map.entry("SLIDE", 1));
    private final ArticleMapper articleMapper;
    private final PasswordEncoder passwordEncoder;
    private final AttachmentService attachmentService;
    private final CommentService commentService;
    private final Map<String, BoardTemplateStrategy> strategyMap;
    private final TenantDomainService tenantDomains;
    private final UserService userService;
    private final HttpServletRequest httpRequest;

    @Transactional(readOnly = true)
    public Page<ArticleDto> getList(String menuKey, String templateCode, int page, int size,
                                    String searchType, String keyword, String metadataKey, String metadataValue,
                                    String sortField, String sortOrder) {
        Map<String, Object> params = new HashMap<>();
        params.put("scope", tenantDomains.requireCurrentScope());
        params.put("menuKey", menuKey);
        params.put("templateCode", templateCode);
        params.put("searchType", searchType);
        params.put("keyword", keyword);
        params.put("metadataKey", metadataKey);
        params.put("metadataValue", metadataValue);
        params.put("sortField", checkedSortField(sortField));
        params.put("sortOrder", checkedSortOrder(sortOrder));
        params.put("offset", page * size);
        params.put("size", size);

        List<ArticleDto> list = articleMapper.selectList(params);
        long total = articleMapper.countList(params);
        return new PageImpl<>(list, PageRequest.of(page, size), total);
    }

    @Transactional
    public ArticleDto getDetail(Long articleId, String password, boolean increaseView) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        ArticleDto article = articleMapper.selectById(scope, articleId);
        if (article == null) {
            throw new RuntimeException("게시글이 존재하지 않습니다.");
        }

        if (Boolean.TRUE.equals(article.getIsSecret())) {
            if (!StringUtils.hasText(password)) {
                throw new RuntimeException("비밀글로 설정된 게시글은 비밀번호가 필요합니다.");
            }
            if (!passwordEncoder.matches(password, article.getPasswordHash())) {
                throw new RuntimeException("비밀번호가 일치하지 않습니다.");
            }
        }

        if (increaseView) {
            articleMapper.updateViewCount(scope, articleId);
        }

        article.setFileList(attachmentService.getFileList("post", String.valueOf(articleId)));
        article.setCommentCount(commentService.countComments("post", String.valueOf(articleId)));

        BoardTemplateStrategy strategy = strategyMap.get(article.getTemplateCode());
        if (strategy != null) {
            strategy.afterLoad(article);
        }

        return article;
    }

    @Transactional(readOnly = true)
    public PrevNextDto getPrevNext(Long articleId, String menuKey, String templateCode, String sortField, String sortOrder) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        sortField = checkedSortField(StringUtils.hasText(sortField) ? sortField : "created_at");
        sortOrder = checkedSortOrder(sortOrder);
        ArticleDto current = articleMapper.selectById(scope, articleId);
        if (current == null) {
            return new PrevNextDto(null, null, null, null);
        }

        Long prevId = articleMapper.selectPrevId(scope, articleId, menuKey, templateCode, sortField, sortOrder);
        String prevTitle = null;
        if (prevId != null) {
            ArticleDto prev = articleMapper.selectById(scope, prevId);
            if (prev != null) prevTitle = prev.getTitle();
        }

        Long nextId = articleMapper.selectNextId(scope, articleId, menuKey, templateCode, sortField, sortOrder);
        String nextTitle = null;
        if (nextId != null) {
            ArticleDto next = articleMapper.selectById(scope, nextId);
            if (next != null) nextTitle = next.getTitle();
        }

        return new PrevNextDto(prevId, nextId, prevTitle, nextTitle);
    }

    @Transactional(readOnly = true)
    public List<ArticleDto> getBanners(String type, Integer limit) {
        Map<String, Object> params = new HashMap<>();
        params.put("scope", tenantDomains.requireCurrentScope());
        params.put("menuKey", "BANNER");
        params.put("templateCode", type);
        params.put("now", LocalDateTime.now());
        params.put("sortField", "order_no");
        params.put("sortOrder", "ASC");
        if (limit != null && limit > 0) {
            params.put("limit", limit);
        }
        return articleMapper.selectBanners(params);
    }

    @Transactional
    public void reorderSlides(List<Long> slideIds) {
        if (slideIds == null || slideIds.isEmpty()) {
            return;
        }
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(httpRequest).userId();
        for (int i = 0; i < slideIds.size(); i++) {
            articleMapper.updateOrderNo(scope, slideIds.get(i), i, actor, httpRequest.getRemoteAddr());
        }
    }

    @Transactional
    public ArticleDto save(ArticleRequest request) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(httpRequest).userId();
        String ip = httpRequest.getRemoteAddr();
        int attachmentLimit = attachmentLimit(request);
        BoardTemplateStrategy strategy = strategyMap.get(request.getTemplateCode());
        if (strategy != null) {
            strategy.validate(request);
        }

        if (StringUtils.hasText(request.getPassword())) {
            request.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }

        if (request.getParentId() != null && request.getParentId() > 0) {
            ArticleDto parent = articleMapper.selectById(scope, request.getParentId());
            if (parent == null) {
                throw new RuntimeException("부모 글이 존재하지 않습니다.");
            }

            Long groupId = parent.getGroupId() != null ? parent.getGroupId() : request.getParentId();
            int newOrderNo = (parent.getOrderNo() != null ? parent.getOrderNo() : 0) + 1;

            Map<String, Object> replyParams = new HashMap<>();
            replyParams.put("scope", scope);
            replyParams.put("actor", actor);
            replyParams.put("ip", ip);
            replyParams.put("groupId", groupId);
            replyParams.put("orderNo", newOrderNo);
            articleMapper.updateReplyOrder(replyParams);

            request.setGroupId(groupId);
            request.setDepth((parent.getDepth() != null ? parent.getDepth() : 0) + 1);
            request.setOrderNo(newOrderNo);
        } else {
            request.setDepth(0);
            request.setOrderNo(0);
        }

        articleMapper.insert(scope, request, actor, ip);

        if (request.getParentId() == null || request.getParentId() == 0) {
            articleMapper.updateGroupId(scope, request.getArticleId());
        }

        attachmentService.attachDraftEditorFiles(request.getEditorDraftRef(), request.getArticleId(), request.getCont());

        List<AttachmentDto> uploadedFiles = attachmentService.saveFiles(
                "post", String.valueOf(request.getArticleId()),
                request.getFiles(), request.getDeletedFileIds(), attachmentLimit, allowedAttachments(request));

        // ★ SINGLE_IMAGE/POPUP/SLIDE 템플릿이고 파일이 1개 이상이면 썸네일로 설정
        if (("SINGLE_IMAGE".equals(request.getTemplateCode()) ||
             "POPUP".equals(request.getTemplateCode()) ||
             "SLIDE".equals(request.getTemplateCode())) &&
            uploadedFiles != null && !uploadedFiles.isEmpty()) {
            articleMapper.updateThumbnail(scope, request.getArticleId(), uploadedFiles.get(0).getFileId(), actor, ip);
        }

        return articleMapper.selectById(scope, request.getArticleId());
    }

    @Transactional
    public ArticleDto update(ArticleRequest request) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(httpRequest).userId();
        String ip = httpRequest.getRemoteAddr();
        ArticleDto existing = articleMapper.selectById(scope, request.getArticleId());
        if (existing == null) {
            throw new RuntimeException("존재하지 않는 게시글입니다.");
        }
        int attachmentLimit = attachmentLimit(request);
        if (!request.getMenuKey().equals(existing.getMenuKey())
                || (!"BANNER".equals(existing.getMenuKey())
                    && !request.getTemplateCode().equals(existing.getTemplateCode()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "게시글의 게시판 유형을 변경할 수 없습니다.");
        }

        if (StringUtils.hasText(request.getPassword()) && !request.getPassword().equals(existing.getPasswordHash())) {
            request.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }

        BoardTemplateStrategy strategy = strategyMap.get(request.getTemplateCode());
        if (strategy != null) {
            strategy.validate(request);
        }

        articleMapper.update(scope, request, actor, ip);

        List<AttachmentDto> uploadedFiles = attachmentService.saveFiles(
                "post", String.valueOf(request.getArticleId()),
                request.getFiles(), request.getDeletedFileIds(), attachmentLimit, allowedAttachments(request));

        attachmentService.reconcilePostEditorFiles(request.getArticleId(), request.getCont());

        if (("SINGLE_IMAGE".equals(request.getTemplateCode()) ||
             "POPUP".equals(request.getTemplateCode()) ||
             "SLIDE".equals(request.getTemplateCode())) &&
            uploadedFiles != null && !uploadedFiles.isEmpty()) {
            articleMapper.updateThumbnail(scope, request.getArticleId(), uploadedFiles.get(0).getFileId(), actor, ip);
        }

        return articleMapper.selectById(scope, request.getArticleId());
    }

    private Set<String> allowedAttachments(ArticleRequest request) {
        return switch (request.getTemplateCode()) {
            case "DEFAULT", "SERMON", "MEMBER_NEWS" -> AttachmentFilePolicy.DOCUMENTS_AND_IMAGES;
            case "PINNABLE" -> AttachmentFilePolicy.NOTICE_FILES;
            default -> AttachmentFilePolicy.IMAGES;
        };
    }

    private static int attachmentLimit(ArticleRequest request) {
        String template = request.getTemplateCode();
        String menu = request.getMenuKey();
        if (!StringUtils.hasText(template) || !StringUtils.hasText(menu)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "게시판 유형이 필요합니다.");
        }
        Integer maximum = ATTACHMENT_LIMITS.get(template);
        String expectedMenu = ("POPUP".equals(template) || "SLIDE".equals(template)) ? "BANNER" : template;
        if (maximum == null || (!expectedMenu.equals(menu)
                && !("DEFAULT".equals(template) && "SERMON".equals(menu)))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 게시판 유형입니다.");
        }
        Integer requested = request.getAttachmentMaxFiles();
        if (requested != null && requested < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "첨부파일 개수 제한이 올바르지 않습니다.");
        }
        return requested == null ? maximum : Math.min(maximum, requested);
    }

    @Transactional
    public void delete(Long articleId) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(httpRequest).userId();
        if (articleMapper.selectById(scope, articleId) == null) {
            throw new IllegalArgumentException("존재하지 않는 게시글입니다.");
        }
        commentService.softDeleteCommentsByRef("post", String.valueOf(articleId));
        attachmentService.softDeleteFilesByRef("post", String.valueOf(articleId));
        articleMapper.softDelete(scope, articleId, actor, httpRequest.getRemoteAddr());
    }

    @Transactional(readOnly = true)
    public boolean verifyPassword(Long articleId, String rawPassword) {
        ArticleDto article = articleMapper.selectById(tenantDomains.requireCurrentScope(), articleId);
        if (article == null || !StringUtils.hasText(article.getPasswordHash())) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, article.getPasswordHash());
    }

    private static String checkedSortField(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        if (!SORT_FIELDS.contains(value)) {
            throw new IllegalArgumentException("지원하지 않는 정렬 항목입니다.");
        }
        return value;
    }

    private static String checkedSortOrder(String value) {
        if (!StringUtils.hasText(value)) {
            return "ASC";
        }
        if (!"ASC".equalsIgnoreCase(value) && !"DESC".equalsIgnoreCase(value)) {
            throw new IllegalArgumentException("지원하지 않는 정렬 순서입니다.");
        }
        return value.toUpperCase(java.util.Locale.ROOT);
    }
}