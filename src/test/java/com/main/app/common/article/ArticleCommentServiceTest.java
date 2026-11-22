package com.main.app.common.article;

import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.AttachmentMapper;
import com.main.app.common.auth.UserService;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.comment.CommentMapper;
import com.main.app.common.comment.CommentService;
import com.main.app.common.comment.dto.CommentDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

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
        service.save(post);
        verify(mapper).insert(scope, post, "actor", "127.0.0.1");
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
