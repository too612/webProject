package com.main.app.common.comment;

import com.main.app.common.comment.dto.CommentDto;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CommentMapper {
    List<CommentDto> selectCommentList(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId, @Param("refId") String refId);
    
    // ★ 추가된 메서드
    Integer countComments(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId, @Param("refId") String refId);

    List<CommentDto> selectReplies(@Param("tenantId") long tenantId, @Param("branchId") long branchId,
                                   @Param("parentCommentId") Long parentCommentId);
    void insertComment(@Param("scope") TenantScope scope, @Param("comment") CommentDto comment,
                       @Param("actor") String actor, @Param("ip") String ip);
    CommentDto selectCommentById(@Param("scope") TenantScope scope, @Param("commentId") Long commentId);
    void updateVote(@Param("scope") TenantScope scope, @Param("commentId") Long commentId,
                    @Param("action") String action, @Param("count") int count,
                    @Param("actor") String actor, @Param("ip") String ip);
    void softDeleteComment(@Param("scope") TenantScope scope, @Param("commentId") Long commentId,
                           @Param("actor") String actor, @Param("ip") String ip);
    void softDeleteCommentsByRef(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId,
                                 @Param("refId") String refId, @Param("actor") String actor, @Param("ip") String ip);
}