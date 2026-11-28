package com.main.app.common.attachment;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.cursor.Cursor;

import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.tenant.TenantScope;

@Mapper
public interface AttachmentMapper {

    /**
     * 파일 단건 등록 (AttachmentDto에 fileUsage 포함)
     */
    int insertFile(AttachmentDto file);

    /**
     * 파일 단건 조회
     */
    AttachmentDto selectFile(@Param("scope") TenantScope scope, @Param("fileId") Long fileId);

    AttachmentDto selectFileByRelativePath(@Param("scope") TenantScope scope, @Param("relativePath") String relativePath);

    boolean existsFileByRelativePath(@Param("relativePath") String relativePath);

    boolean existsPostFileReference(@Param("fileUrl") String fileUrl, @Param("relativePath") String relativePath);

    Cursor<String> selectPostEditorContents();

    List<AttachmentDto> selectDraftEditorFiles(@Param("scope") TenantScope scope,
            @Param("refId") String refId, @Param("actor") String actor);

    int attachDraftEditorFile(@Param("scope") TenantScope scope, @Param("fileId") Long fileId,
            @Param("draftRef") String draftRef, @Param("refId") String refId,
            @Param("filePath") String filePath, @Param("relativePath") String relativePath,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 게시글(post) 첨부의 공개 여부 판별용 비밀글 플래그 조회
     * <p>
     * 게시글이 없거나 삭제된 경우 null 을 반환한다(공개 대상 아님으로 판단).
     *
     * @param refId com_file.ref_id (게시글 번호)
     */
    Boolean selectPostSecretFlag(@Param("scope") TenantScope scope, @Param("refId") String refId);

    /**
     * 설교(sermon) 첨부의 공개 여부 판별용 비밀글 플래그 조회
     * <p>
     * 설교가 없거나 삭제된 경우 null 을 반환한다(공개 대상 아님으로 판단).
     *
     * @param refId com_file.ref_id (설교 번호)
     */
    Boolean selectSermonSecretFlag(@Param("scope") TenantScope scope, @Param("refId") String refId);

    /**
     * pgmId + refId 기준 파일 목록 조회 (file_usage='attachment'만 기본 조회)
     */
    List<AttachmentDto> selectFileList(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId,
            @Param("refId") String refId);

    /**
     * pgmId + refId + fileUsage 기준 파일 목록 조회 (선택적 필터)
     */
    List<AttachmentDto> selectFileListByUsage(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId,
            @Param("refId") String refId,
            @Param("fileUsage") String fileUsage);

    /**
     * 파일 단건 소프트 삭제
     */
    int softDeleteFile(@Param("scope") TenantScope scope, @Param("fileId") Long fileId,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * 현재 업무의 첨부파일만 소프트 삭제
     */
    int softDeleteFileByRef(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId,
            @Param("refId") String refId, @Param("fileId") Long fileId,
            @Param("actor") String actor, @Param("ip") String ip);

    /**
     * pgmId + refId 기준 전체 소프트 삭제
     */
    int softDeleteFilesByRef(@Param("scope") TenantScope scope, @Param("pgmId") String pgmId,
            @Param("refId") String refId, @Param("actor") String actor, @Param("ip") String ip);
}