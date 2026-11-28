package com.main.app.common.article;

import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.article.dto.ArticleDto;
import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.AttachmentMapper;
import com.main.app.common.attachment.AttachmentFilePolicy;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.auth.UserService;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.comment.CommentMapper;
import com.main.app.common.comment.CommentService;
import com.main.app.common.comment.dto.CommentDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ArticleCommentServiceTest {
    private final TenantScope scope = new TenantScope(101, 2);
    private final TenantDomainService domains = mock(TenantDomainService.class);
    private final UserService users = mock(UserService.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void postCreationUsesSessionActorRatherThanRequestAuthor() {
        var mapper = mock(ArticleMapper.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), mock(AttachmentService.class),
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        request.setRemoteAddr("127.0.0.1");
        var post = new ArticleRequest();
        post.setRqstId("untrusted");
        post.setTemplateCode("DEFAULT");
        post.setMenuKey("DEFAULT");
        service.save(post);
        verify(mapper).insert(scope, post, "actor", "127.0.0.1");
    }

    @Test
    void postSaveAndUpdateUseSharedFileSavingAndKeepThumbnailBehavior() {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        request.setRemoteAddr("127.0.0.1");
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setTemplateCode("SINGLE_IMAGE");
        post.setMenuKey("SINGLE_IMAGE");
        post.setAttachmentMaxFiles(100);
        List<MultipartFile> files = List.of(mock(MultipartFile.class));
        post.setFiles(files);
        var uploaded = new AttachmentDto();
        uploaded.setFileId(19L);
        when(attachments.saveFiles("post", "42", files, null, 1, AttachmentFilePolicy.IMAGES)).thenReturn(List.of(uploaded));
        var existing = new ArticleDto();
        existing.setMenuKey("SINGLE_IMAGE");
        existing.setTemplateCode("SINGLE_IMAGE");
        when(mapper.selectById(scope, 42L)).thenReturn(existing);

        service.save(post);
        service.update(post);

        verify(attachments, times(2)).saveFiles("post", "42", files, null, 1, AttachmentFilePolicy.IMAGES);
        verify(mapper, times(2)).updateThumbnail(scope, 42L, 19L, "actor", "127.0.0.1");
    }

    @Test
    void postUpdatePassesDeletionWithoutNewFilesAndPropagatesFailure() {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setTemplateCode("DEFAULT");
        post.setMenuKey("DEFAULT");
        post.setDeletedFileIds(List.of(19L));
        var existing = new ArticleDto();
        existing.setMenuKey("DEFAULT");
        existing.setTemplateCode("DEFAULT");
        when(mapper.selectById(scope, 42L)).thenReturn(existing);
        when(attachments.saveFiles("post", "42", null, List.of(19L), 5, AttachmentFilePolicy.DOCUMENTS_AND_IMAGES))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> service.update(post)).isInstanceOf(ResponseStatusException.class);
        verify(attachments).saveFiles("post", "42", null, List.of(19L), 5, AttachmentFilePolicy.DOCUMENTS_AND_IMAGES);
    }

    @Test
    void postUsesServerLimitWhenClientOmitsOrRaisesIt() {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setMenuKey("GALLERY");
        post.setTemplateCode("GALLERY");
        service.save(post);
        post.setAttachmentMaxFiles(100);
        service.save(post);
        verify(attachments, times(2)).saveFiles("post", "42", null, null, 10, AttachmentFilePolicy.IMAGES);
    }

    @ParameterizedTest
    @CsvSource({
            "DEFAULT,DEFAULT,5", "SERMON,DEFAULT,5", "SERMON,SERMON,5",
            "MEMBER_NEWS,MEMBER_NEWS,5", "PINNABLE,PINNABLE,3",
            "GALLERY,GALLERY,10", "MISSION_GALLERY,MISSION_GALLERY,10",
            "SCHOOL_GALLERY,SCHOOL_GALLERY,10", "YOUTH_GALLERY,YOUTH_GALLERY,10",
            "SINGLE_IMAGE,SINGLE_IMAGE,1", "BANNER,POPUP,1", "BANNER,SLIDE,1"
    })
    void postUsesTheConfiguredServerLimit(String menu, String template, int limit) {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setMenuKey(menu);
        post.setTemplateCode(template);
        service.save(post);
        verify(attachments).saveFiles(eq("post"), eq("42"), isNull(), isNull(), eq(limit), anySet());
    }

    @Test
    void rejectsChangingBoardToBypassAttachmentPolicy() {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var existing = new ArticleDto();
        existing.setMenuKey("SINGLE_IMAGE");
        existing.setTemplateCode("SINGLE_IMAGE");
        when(mapper.selectById(scope, 42L)).thenReturn(existing);
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setMenuKey("GALLERY");
        post.setTemplateCode("GALLERY");
        assertThatThrownBy(() -> service.update(post))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("게시판 유형");
        verify(mapper, never()).update(any(), any(), any(), any());
        verifyNoInteractions(attachments);
    }

    @Test
    void rejectsMismatchedOrUnknownBoardOnCreation() {
        var mapper = mock(ArticleMapper.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), mock(AttachmentService.class),
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var post = new ArticleRequest();
        post.setMenuKey("SINGLE_IMAGE");
        post.setTemplateCode("GALLERY");
        assertThatThrownBy(() -> service.save(post)).isInstanceOf(ResponseStatusException.class);
        post.setMenuKey("UNKNOWN");
        post.setTemplateCode("UNKNOWN");
        assertThatThrownBy(() -> service.save(post)).isInstanceOf(ResponseStatusException.class);
        verify(mapper, never()).insert(any(), any(), any(), any());
    }

    @Test
    void bannerCanChangeBetweenPopupAndSlide() {
        var mapper = mock(ArticleMapper.class);
        var attachments = mock(AttachmentService.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), attachments,
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        var existing = new ArticleDto();
        existing.setMenuKey("BANNER");
        existing.setTemplateCode("POPUP");
        when(mapper.selectById(scope, 42L)).thenReturn(existing);
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setMenuKey("BANNER");
        post.setTemplateCode("SLIDE");
        service.update(post);
        verify(attachments).saveFiles("post", "42", null, null, 1, AttachmentFilePolicy.IMAGES);
    }

    @Test
    void postRequestAcceptsStringAndNumericDeletionIds() {
        var body = new ObjectMapper().readValue("{\"deletedFileIds\":[\"19\",20]}", ArticleRequest.class);
        assertThat(body.getDeletedFileIds()).containsExactly(19L, 20L);
    }

    @Test
    void commentsUseSessionActorAndRejectParentFromAnotherPost() {
        var mapper = mock(CommentMapper.class);
        var service = new CommentService(mapper, mock(PasswordEncoder.class), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        request.setRemoteAddr("127.0.0.1");
        var comment = new CommentDto();
        comment.setPgmId("post");
        comment.setRefId("1");
        comment.setInsId("untrusted");
        service.saveComment(comment);
        verify(mapper).insertComment(scope, comment, "actor", "127.0.0.1");

        var parent = new CommentDto();
        parent.setPgmId("post");
        parent.setRefId("2");
        comment.setParentCommentId(7L);
        when(mapper.selectCommentById(scope, 7L)).thenReturn(parent);
        assertThatThrownBy(() -> service.saveComment(comment)).isInstanceOf(IllegalArgumentException.class);
        verify(mapper, times(1)).insertComment(any(), any(), any(), any());
    }

    @Test
    void postListRejectsUntrustedSortExpressions() {
        var mapper = mock(ArticleMapper.class);
        var service = new ArticleService(mapper, mock(PasswordEncoder.class), mock(AttachmentService.class),
                mock(CommentService.class), Map.of(), domains, users, request);
        when(domains.requireCurrentScope()).thenReturn(scope);
        assertThatThrownBy(() -> service.getList(null, null, 0, 10, null, null, null, null,
                "created_at DESC, post_id", "ASC")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    void attachmentDeletionUsesCurrentUserAndRequestIp() {
        var mapper = mock(AttachmentMapper.class);
        var service = new AttachmentService(mapper, domains, users);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(user());
        request.setRemoteAddr("127.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            service.softDeleteFilesByRef("post", "1");
            verify(mapper).softDeleteFilesByRef(scope, "post", "1", "actor", "127.0.0.1");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    private static UserDto.CurrentUser user() {
        return new UserDto.CurrentUser(1L, "actor", "name", "a@example.test", null, "A",
                null, null, null, null, null);
    }
}
