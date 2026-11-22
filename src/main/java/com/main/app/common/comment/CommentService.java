package com.main.app.common.comment;

import com.main.app.common.comment.dto.CommentDto;
import com.main.app.common.auth.UserService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentMapper commentMapper;
    private final PasswordEncoder passwordEncoder;
    private final TenantDomainService tenantDomains;
    private final UserService userService;
    private final HttpServletRequest request;

    @Transactional(readOnly = true)
    public List<CommentDto> getCommentList(String pgmId, String refId) {
        return commentMapper.selectCommentList(tenantDomains.requireCurrentScope(), pgmId, refId);
    }

    // ★ 추가된 메서드 (countComments)
    @Transactional(readOnly = true)
    public int countComments(String pgmId, String refId) {
        Integer count = commentMapper.countComments(tenantDomains.requireCurrentScope(), pgmId, refId);
        return count != null ? count : 0;
    }

    @Transactional
    public void saveComment(CommentDto comment) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(request).userId();
        if (comment.getParentCommentId() != null) {
            CommentDto parent = commentMapper.selectCommentById(scope, comment.getParentCommentId());
            if (parent == null || !java.util.Objects.equals(parent.getPgmId(), comment.getPgmId())
                    || !java.util.Objects.equals(parent.getRefId(), comment.getRefId())) {
                throw new IllegalArgumentException("같은 게시물의 부모 댓글을 찾을 수 없습니다.");
            }
        }
        if (StringUtils.hasText(comment.getPassword())) {
            comment.setPassword(passwordEncoder.encode(comment.getPassword()));
        }
        commentMapper.insertComment(scope, comment, actor, request.getRemoteAddr());
    }

    @Transactional(readOnly = true)
    public CommentDto getComment(Long commentId) {
        return commentMapper.selectCommentById(tenantDomains.requireCurrentScope(), commentId);
    }

    @Transactional
    public void handleVote(Long commentId, String action, String previousVote) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String actor = userService.requireCurrentUser(request).userId();
        String ip = request.getRemoteAddr();
        if (previousVote == null) {
            commentMapper.updateVote(scope, commentId, action, 1, actor, ip);
            return;
        }
        if (previousVote.equals(action)) {
            commentMapper.updateVote(scope, commentId, action, -1, actor, ip);
            return;
        }
        String reverseAction = action.equals("like") ? "dislike" : "like";
        commentMapper.updateVote(scope, commentId, reverseAction, -1, actor, ip);
        commentMapper.updateVote(scope, commentId, action, 1, actor, ip);
    }

    @Transactional
    public void deleteComment(Long commentId) {
        commentMapper.softDeleteComment(tenantDomains.requireCurrentScope(), commentId,
                userService.requireCurrentUser(request).userId(), request.getRemoteAddr());
    }

    @Transactional
    public void softDeleteCommentsByRef(String pgmId, String refId) {
        commentMapper.softDeleteCommentsByRef(tenantDomains.requireCurrentScope(), pgmId, refId,
                userService.requireCurrentUser(request).userId(), request.getRemoteAddr());
    }

    public boolean isValidPassword(Long commentId, String rawPassword) {
        CommentDto comment = commentMapper.selectCommentById(tenantDomains.requireCurrentScope(), commentId);
        if (comment == null || !StringUtils.hasText(comment.getPassword()))
            return false;
        return passwordEncoder.matches(rawPassword, comment.getPassword());
    }
}