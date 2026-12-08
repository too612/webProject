package com.main.app.common.attachment;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.auth.PermissionService;
import com.main.app.common.attachment.dto.AttachmentDto;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/common/files")
@Slf4j
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final PermissionService permissionService;
    public AttachmentController(AttachmentService attachmentService, PermissionService permissionService) {
        this.attachmentService = attachmentService;
        this.permissionService = permissionService;
    }

    /**
     * 단건 파일 업로드
     * POST /api/common/files/upload
     * - pgmId, refId, fileUsage 를 받아 com_file 에 저장
     * - fileUsage 기본값: 'attachment'
     * - 프론트엔드 attachmentApi.upload() 에서 호출
     */
    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<AttachmentDto>> uploadFile(
            @RequestParam("pgmId") String pgmId,
            @RequestParam("refId") String refId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "fileUsage", defaultValue = "attachment") String fileUsage) {

        if ("pastor".equals(pgmId)) permissionService.requirePermission("PROGRAM_PASTOR", "CREATE", "UPDATE");
        AttachmentDto saved = attachmentService.uploadFile(pgmId, refId, file, null, fileUsage);
        return ResponseEntity.ok(ApiResponse.ok(saved, "파일이 업로드되었습니다."));
    }

    /**
     * pgmId + refId 기준 파일 목록 조회 (기본: attachment만)
     * GET /api/common/files?pgmId={pgmId}&refId={refId}
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<AttachmentDto>>> getFileList(
            @RequestParam("pgmId") String pgmId,
            @RequestParam("refId") String refId) {
        // 비공개 그룹(비밀글·비공개 도메인)은 존재 여부를 노출하지 않도록 빈 목록으로 응답한다.
        if (attachmentService.isGroupBlocked(pgmId, refId)) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(attachmentService.getFileList(pgmId, refId)));
    }

    /**
     * pgmId + refId + fileUsage 기준 파일 목록 조회 (선택)
     * GET /api/common/files/list?pgmId={pgmId}&refId={refId}&fileUsage={fileUsage}
     */
    @GetMapping("/list")
    public ResponseEntity<ApiResponse<List<AttachmentDto>>> getFileListByUsage(
            @RequestParam("pgmId") String pgmId,
            @RequestParam("refId") String refId,
            @RequestParam("fileUsage") String fileUsage) {
        if (attachmentService.isGroupBlocked(pgmId, refId)) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(attachmentService.getFileListByUsage(pgmId, refId, fileUsage)));
    }

    /**
     * 파일 단건 다운로드
     * GET /api/common/files/{fileId}/download
     */
    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> downloadFile(@PathVariable("fileId") Long fileId) {
        AttachmentDto file = attachmentService.getFile(fileId);
        // 비공개 첨부(비밀글·비공개 도메인)는 존재 여부를 노출하지 않도록 404 로 응답한다.
        if (attachmentService.isFileBlocked(file))
            return ResponseEntity.notFound().build();

        if (file == null)
            return ResponseEntity.notFound().build();

        if (!StringUtils.hasText(file.getFilePath()))
            return ResponseEntity.notFound().build();

        java.nio.file.Path path = Paths.get(file.getFilePath());
        if (!Files.exists(path))
            return ResponseEntity.notFound().build();

        try {
            Resource resource = new UrlResource(path.toUri());
            String encodedFileName = URLEncoder.encode(file.getOrgFileNm(), StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");
            String disposition = "attachment; filename*=UTF-8''" + encodedFileName;

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(resource);
        } catch (MalformedURLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * pgmId + refId 기준 전체 파일 ZIP 다운로드
     * GET /api/common/files/downloadZip?pgmId={pgmId}&refId={refId}
     */
    @GetMapping("/downloadZip")
    public ResponseEntity<StreamingResponseBody> downloadZip(
            @RequestParam("pgmId") String pgmId,
            @RequestParam("refId") String refId) {
        if (attachmentService.isGroupBlocked(pgmId, refId))
            return ResponseEntity.notFound().build();

        List<AttachmentDto> files = attachmentService.getFileList(pgmId, refId);

        if (files == null || files.isEmpty())
            return ResponseEntity.notFound().build();

        for (AttachmentDto file : files) {
            if (!StringUtils.hasText(file.getFilePath())
                    || !Files.isRegularFile(Paths.get(file.getFilePath()))
                    || !Files.isReadable(Paths.get(file.getFilePath()))) {
                log.error("ZIP download file missing or unreadable: fileId={}", file.getFileId());
                throw new ResponseStatusException(HttpStatus.CONFLICT, "첨부파일을 확인할 수 없어 ZIP을 생성할 수 없습니다.");
            }
        }

        StreamingResponseBody body = output -> {
            try (ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
                for (AttachmentDto file : files) {
                    Path path = Paths.get(file.getFilePath());
                    String originalName = StringUtils.hasText(file.getOrgFileNm())
                            ? file.getOrgFileNm().replace('\\', '/') : "file";
                    originalName = originalName.substring(originalName.lastIndexOf('/') + 1);
                    zip.putNextEntry(new ZipEntry(file.getFileId() + "_" + originalName));
                    Files.copy(path, zip);
                    zip.closeEntry();
                }
                zip.finish();
            } catch (IOException exception) {
                log.error("ZIP download failed while streaming: pgmId={}, refId={}", pgmId, refId, exception);
                throw exception;
            }
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"download.zip\"")
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(body);
    }

    /**
     * 파일 단건 소프트 삭제
     * DELETE /api/common/files/{fileId}
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@PathVariable("fileId") Long fileId) {
        AttachmentDto target = attachmentService.getFile(fileId);
        if (target != null && "pastor".equals(target.getPgmId())) {
            permissionService.requirePermission("PROGRAM_PASTOR", "UPDATE");
        }
        boolean deleted = attachmentService.softDeleteFile(fileId);
        if (!deleted) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.fail(HttpStatus.NOT_FOUND.value(), "파일을 찾을 수 없습니다."));
        }
        return ResponseEntity.ok(ApiResponse.ok(null, "파일이 삭제되었습니다."));
    }

    @DeleteMapping("/draft/{draftRef}")
    public ResponseEntity<ApiResponse<Void>> discardDraftEditorFiles(@PathVariable("draftRef") String draftRef) {
        attachmentService.discardDraftEditorFiles(draftRef);
        return ResponseEntity.ok(ApiResponse.ok(null, "임시 이미지가 정리되었습니다."));
    }
}