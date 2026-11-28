package com.main.app.common.attachment;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

import org.springframework.dao.DataAccessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.auth.UserService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@Slf4j
public class AttachmentService {

    /**
     * 비로그인 사용자에게도 공개되는 첨부 도메인.
     * <p>
     * official 은 공개 홈페이지이므로 게시글(post)·설교(sermon)·연혁(history)·교역자(pastor) 첨부는 로그인 없이
     * 내려받을 수 있어야 한다. ERP/시스템 등 그 외 도메인의 첨부는 공개 대상이 아니므로 인증이 필요하다.
     */
    private static final Set<String> PUBLIC_PGM_IDS = Set.of("post", "sermon", "history", "pastor");
    private static final String POST_PGM_ID = "post";
    private static final String SERMON_PGM_ID = "sermon";
    private static final String EDITOR_USAGE = "editor";
    private static final String ATTACHMENT_USAGE = "attachment";

    private final AttachmentMapper attachmentMapper;
    private final TenantDomainService tenantDomainService;
    private final UserService userService;
    private final Path storageRoot;

    /**
     * 공통 저장 루트(data)를 사용하는 운영용 서비스를 생성한다.
     */
    @Autowired
    public AttachmentService(AttachmentMapper attachmentMapper, TenantDomainService tenantDomainService, UserService userService) {
        this(attachmentMapper, tenantDomainService, userService, Paths.get("./data/"));
    }

    /**
     * 지정한 저장 루트를 사용하는 서비스를 생성한다. 테스트에서 임시 경로를 전달한다.
     */
    AttachmentService(AttachmentMapper attachmentMapper, TenantDomainService tenantDomainService,
            UserService userService, Path storageRoot) {
        this.attachmentMapper = attachmentMapper;
        this.tenantDomainService = tenantDomainService;
        this.userService = userService;
        this.storageRoot = storageRoot;
    }

    // 공개 접근

    /**
     * 비로그인 사용자의 단일 파일 접근을 공개 정책에 따라 제한한다.
     * 로그인 사용자는 여기서 차단하지 않으므로 별도의 권한 정책이 필요하다.
     * @return 차단 대상이면 true
     */
    public boolean isFileBlocked(AttachmentDto file) {
        if (file != null && POST_PGM_ID.equals(file.getPgmId()) && isDraftRef(file.getRefId())) {
            return isAnonymous() || !userService.requireCurrentUser(currentRequest()).userId().equals(file.getUploaderId());
        }
        return isAnonymous() && !isPubliclyDownloadable(file);
    }

    /**
     * 비로그인 사용자의 파일 목록·ZIP·댓글 그룹 접근을 공개 정책에 따라 제한한다.
     * @return 차단 대상이면 true
     */
    public boolean isGroupBlocked(String pgmId, String refId) {
        if (POST_PGM_ID.equals(pgmId) && isDraftRef(refId)) {
            return true;
        }
        return isAnonymous() && !isPubliclyDownloadableGroup(pgmId, refId);
    }

    /**
     * 비로그인 사용자에게 내려도 되는 파일인지 판별한다.
     * <p>
     * - 공개 도메인({@link #PUBLIC_PGM_IDS})이 아니면 공개하지 않는다.
     * - 게시글(post)·설교(sermon) 첨부는 비밀글·삭제된 원본의 첨부를 공개하지 않는다.
     * 인증 상태는 확인하지 않으며 파일에 기록된 기관·사업장 범위로 판단한다.
     * @return 공개 가능한 파일이면 true
     */
    public boolean isPubliclyDownloadable(AttachmentDto file) {
        if (file == null || file.getPgmId() == null) {
            return false;
        }
        if (!PUBLIC_PGM_IDS.contains(file.getPgmId())) {
            return false;
        }
        return isPublicRef(scope(file), file.getPgmId(), file.getRefId(), file.getFileUsage());
    }

    /**
     * 현재 기관·사업장의 pgmId + refId 그룹(파일 목록·ZIP·댓글) 공개 여부를 판단한다.
     * 인증 상태는 확인하지 않으며 일반 첨부 용도 기준으로 판단한다.
     * @return 공개 가능한 그룹이면 true
     */
    public boolean isPubliclyDownloadableGroup(String pgmId, String refId) {
        if (pgmId == null || !PUBLIC_PGM_IDS.contains(pgmId)) {
            return false;
        }
        return isPublicRef(currentScope(), pgmId, refId, ATTACHMENT_USAGE);
    }

    // 첨부 저장

    public void validateFiles(List<MultipartFile> files, Set<String> allowedExtensions) {
        AttachmentFilePolicy.validate(files, allowedExtensions);
    }

    /**
     * 기존 즉시 업로드 API를 용도별 저장 함수로 연결한다.
     * 게시글의 일반 첨부는 업무 저장을 통해서만 등록한다.
     * @param pgmId 업무 프로그램 ID
     * @param refId 업무 참조 ID
     * @param file 업로드할 파일 한 개
     * @param description 파일 설명
     * @param fileUsage 파일 용도(editor, attachment 등)
     * @return 저장한 파일의 메타데이터
     */
    @Transactional
    public AttachmentDto uploadFile(String pgmId, String refId, MultipartFile file,
            String description, String fileUsage) {
        if ((POST_PGM_ID.equals(pgmId) || "pastor".equals(pgmId)) && !EDITOR_USAGE.equals(fileUsage)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "업무 첨부파일은 업무 저장 시 등록해야 합니다.");
        }
        if (EDITOR_USAGE.equals(fileUsage)) {
            return uploadEditorImage(pgmId, refId, file, description);
        }
        if ("history".equals(pgmId)) {
            AttachmentFilePolicy.validate(List.of(file), AttachmentFilePolicy.IMAGES);
        }
        if ((ATTACHMENT_USAGE.equals(fileUsage) || !StringUtils.hasText(fileUsage)) && description == null) {
            return saveFiles(pgmId, refId, List.of(file), null, null).get(0);
        }
        return storeFile(pgmId, refId, file, description, fileUsage);
    }

    /**
     * 업무 저장 전에 에디터 이미지를 즉시 업로드한다.
     * 업무 저장과는 별도 트랜잭션으로 호출될 수 있다.
     * @param pgmId 업무 프로그램 ID
     * @param refId 업무 참조 ID. 업무 생성 전에는 임시 ID를 사용할 수 있다.
     * @param file 업로드할 이미지 파일
     * @param description 파일 설명
     * @return 저장한 이미지의 메타데이터
     */
    @Transactional
    public AttachmentDto uploadEditorImage(String pgmId, String refId, MultipartFile file, String description) {
        if (POST_PGM_ID.equals(pgmId) && !isNumeric(refId)
                && !"temp".equals(refId) && !isDraftRef(refId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "임시 첨부 참조가 올바르지 않습니다.");
        }
        AttachmentFilePolicy.validate(List.of(file), AttachmentFilePolicy.IMAGES);
        return storeFile(pgmId, refId, file, description, EDITOR_USAGE);
    }

    /**
     * 업무 참조의 삭제 대상과 신규 첨부를 같은 트랜잭션에서 처리한다.
     * 삭제 대상은 현재 기관·사업장과 업무 참조가 일치해야 한다.
     * 제한이 있으면 삭제 후 남은 파일과 신규 파일의 합계를 검증한다.
     * 확장자 정책이 없는 레거시 호출용이며 새 업무는 정책 인자가 있는 저장 함수를 사용한다.
     * @param pgmId 업무 프로그램 ID
     * @param refId 업무 참조 ID
     * @param files 신규 파일 목록. 변경이 없으면 null 또는 빈 목록
     * @param deletedFileIds 삭제할 기존 파일 ID 목록. 변경이 없으면 null 또는 빈 목록
     * @param maxFiles 허용할 전체 일반 첨부 수. null이면 개수 제한 없음
     * @return 새로 저장한 파일 목록. 신규 파일이 없으면 빈 목록
     */
    @Transactional
    public List<AttachmentDto> saveFiles(String pgmId, String refId, List<MultipartFile> files,
            List<Long> deletedFileIds, Integer maxFiles) {
        if (maxFiles != null && maxFiles < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "첨부파일 개수 제한이 올바르지 않습니다.");
        }
        if (deletedFileIds != null && !deletedFileIds.isEmpty()) {
            TenantScope scope = currentScope();
            HttpServletRequest request = currentRequest();
            String actor = userService.requireCurrentUser(request).userId();
            for (Long fileId : deletedFileIds) {
                if (fileId == null || attachmentMapper.softDeleteFileByRef(
                        scope, pgmId, refId, fileId, actor, request.getRemoteAddr()) != 1) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "첨부파일을 찾을 수 없습니다.");
                }
            }
        }
        if (maxFiles != null && ((files != null && !files.isEmpty())
                || (deletedFileIds != null && !deletedFileIds.isEmpty()))) {
            int existingCount = attachmentMapper.selectFileList(currentScope(), pgmId, refId).size();
            int newCount = files == null ? 0 : files.size();
            if ((long) existingCount + newCount > maxFiles) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "첨부파일은 최대 " + maxFiles + "개까지 등록할 수 있습니다.");
            }
        }
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<AttachmentDto> results = new ArrayList<>();
        for (MultipartFile file : files) {
            results.add(storeFile(pgmId, refId, file, null, ATTACHMENT_USAGE));
        }
        return results;
    }

    /**
     * 업무의 서버 확장자 정책을 검증한 뒤 삭제·신규 등록을 처리한다.
     * 새 업무는 검증을 생략하지 않도록 이 저장 계약을 사용한다.
     */
    @Transactional
    public List<AttachmentDto> saveFiles(String pgmId, String refId, List<MultipartFile> files,
            List<Long> deletedFileIds, Integer maxFiles, Set<String> allowedExtensions) {
        if (allowedExtensions == null || allowedExtensions.isEmpty()) {
            throw new IllegalArgumentException("업무 첨부파일의 허용 확장자 정책이 필요합니다.");
        }
        validateFiles(files, allowedExtensions);
        return saveFiles(pgmId, refId, files, deletedFileIds, maxFiles);
    }

    /**
     * 사업장별 단일 업무의 첨부 변경을 저장한다. maxFiles가 null이면 개수 제한이 없다.
     * '단일 업무'는 사업장별 업무 데이터가 한 건이라는 뜻이며 첨부 파일 수를 뜻하지 않는다.
     * @see #saveFiles(String, String, List, List, Integer)
     */
    @Transactional
    public List<AttachmentDto> saveScopeFiles(String pgmId, List<MultipartFile> files,
            List<Long> deletedFileIds, Integer maxFiles) {
        return saveFiles(pgmId, scopeRef(currentScope()), files, deletedFileIds, maxFiles);
    }

    @Transactional
    public List<AttachmentDto> saveScopeFiles(String pgmId, List<MultipartFile> files,
            List<Long> deletedFileIds, Integer maxFiles, Set<String> allowedExtensions) {
        return saveFiles(pgmId, scopeRef(currentScope()), files, deletedFileIds, maxFiles, allowedExtensions);
    }

    /**
     * 새 게시글의 임시 에디터 이미지를 같은 작성자와 사업장 범위에서 실제 업무키로 연결한다.
     * 원본은 커밋 전까지 유지하고 롤백 시 새 경로만 정리한다.
     */
    @Transactional
    public void attachDraftEditorFiles(String draftRef, Long postId, String contentHtml) {
        if (draftRef == null) return;
        if (!isDraftRef(draftRef) || postId == null || postId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "임시 첨부 참조가 올바르지 않습니다.");
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("임시 첨부 연결에는 트랜잭션이 필요합니다.");
        }
        TenantScope scope = currentScope();
        HttpServletRequest request = currentRequest();
        String actor = userService.requireCurrentUser(request).userId();
        Path root = storageRoot.toAbsolutePath().normalize();
        List<AttachmentDto> drafts = attachmentMapper.selectDraftEditorFiles(scope, draftRef, actor);
        Set<String> imagePaths = editorImagePaths(contentHtml);
        if (drafts.isEmpty() && imagePaths.stream().anyMatch(path ->
                path.startsWith("/api/common/files/") || path.startsWith("/data/"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "연결할 임시 첨부를 찾을 수 없습니다.");
        }
        for (AttachmentDto file : drafts) {
            if (imagePaths.contains("/data/" + file.getRelativePath())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "임시 이미지는 파일 다운로드 URL로 본문에 삽입해야 합니다.");
            }
            if (!imagePaths.contains("/api/common/files/" + file.getFileId() + "/download")) {
                softDeleteUnreferencedEditorFile(file, scope, actor, request.getRemoteAddr());
                continue;
            }
            try {
                Path source = Path.of(file.getFilePath()).toAbsolutePath().normalize();
                if (!source.startsWith(root) || !source.toRealPath().startsWith(root.toRealPath())
                        || source.getParent() == null
                        || !source.getParent().getFileName().toString().equals(storageSegment("ref", draftRef, 100))) {
                    throw new IllegalStateException("임시 첨부 경로가 올바르지 않습니다.");
                }
                Path directory = source.getParent().getParent().resolve(storageSegment("ref", Long.toString(postId), 100));
                Files.createDirectories(directory);
                if (!directory.toRealPath().startsWith(root.toRealPath())) {
                    throw new IllegalStateException("첨부 연결 경로가 올바르지 않습니다.");
                }
                Path target = directory.resolve(source.getFileName());
                Files.createFile(target);
                try {
                    registerDraftMoveCleanup(source, target);
                } catch (RuntimeException exception) {
                    deleteNewFile(target);
                    throw exception;
                }
                try {
                    Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException exception) {
                    deleteNewFile(target);
                    throw exception;
                }
                String relativePath = root.relativize(target).toString().replace('\\', '/');
                String filePath = storageRoot.resolve(relativePath).toString().replace('\\', '/');
                if (attachmentMapper.attachDraftEditorFile(scope, file.getFileId(), draftRef,
                        Long.toString(postId), filePath, relativePath, actor, request.getRemoteAddr()) != 1) {
                    throw new IllegalStateException("임시 첨부 연결에 실패했습니다.");
                }
            } catch (IOException exception) {
                throw new IllegalStateException("임시 첨부 파일을 연결하지 못했습니다.", exception);
            }
        }
    }

    /**
     * 작성 취소 시 작성자 소유의 draft만 소프트 삭제한다.
     * 저장된 본문이 참조하는 파일과 물리 파일은 보존한다.
     */
    @Transactional
    public void discardDraftEditorFiles(String draftRef) {
        if (!isDraftRef(draftRef)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "임시 첨부 참조가 올바르지 않습니다.");
        }
        TenantScope scope = currentScope();
        HttpServletRequest request = currentRequest();
        String actor = userService.requireCurrentUser(request).userId();
        for (AttachmentDto file : attachmentMapper.selectDraftEditorFiles(scope, draftRef, actor)) {
            softDeleteUnreferencedEditorFile(file, scope, actor, request.getRemoteAddr());
        }
    }

    /**
     * 게시글 수정 후 본문에서 제거된 에디터 이미지를 정리한다.
     * 다른 본문이 참조하거나 레거시 용도로 등록된 파일은 보존한다.
     */
    @Transactional
    public void reconcilePostEditorFiles(Long postId, String contentHtml) {
        if (postId == null || postId <= 0) {
            throw new IllegalArgumentException("게시글 번호가 올바르지 않습니다.");
        }
        TenantScope scope = currentScope();
        HttpServletRequest request = currentRequest();
        String actor = userService.requireCurrentUser(request).userId();
        Set<String> imagePaths = editorImagePaths(contentHtml);
        for (AttachmentDto file : attachmentMapper.selectFileListByUsage(
                scope, POST_PGM_ID, Long.toString(postId), EDITOR_USAGE)) {
            if (!imagePaths.contains("/api/common/files/" + file.getFileId() + "/download")
                    && !imagePaths.contains("/data/" + file.getRelativePath())) {
                softDeleteUnreferencedEditorFile(file, scope, actor, request.getRemoteAddr());
            }
        }
    }

    // 첨부 조회

    /**
     * 현재 기관·사업장의 삭제되지 않은 파일 한 건을 조회한다.
     * @return 파일 메타데이터. 없으면 null
     */
    public AttachmentDto getFile(Long fileId) {
        return attachmentMapper.selectFile(currentScope(), fileId);
    }

    /**
     * 정적 URL에 대응하는 현재 사업장의 활성 첨부를 조회한다.
     */
    public AttachmentDto getFileByRelativePath(String relativePath) {
        return attachmentMapper.selectFileByRelativePath(currentScope(), relativePath);
    }

    public boolean hasRegisteredRelativePath(String relativePath) {
        return attachmentMapper.existsFileByRelativePath(relativePath);
    }

    /**
     * 현재 기관·사업장과 업무 참조에 속한 일반 첨부 목록을 조회한다.
     * file_usage가 attachment이거나 NULL인 삭제되지 않은 파일을 반환한다.
     */
    public List<AttachmentDto> getFileList(String pgmId, String refId) {
        return attachmentMapper.selectFileList(currentScope(), pgmId, refId);
    }

    /**
     * 사업장별 단일 업무의 첨부 목록을 조회한다.
     */
    public List<AttachmentDto> getScopeFileList(String pgmId) {
        return getFileList(pgmId, scopeRef(currentScope()));
    }

    /**
     * 현재 기관·사업장과 업무 참조에서 지정한 용도의 파일 목록을 조회한다.
     */
    public List<AttachmentDto> getFileListByUsage(String pgmId, String refId, String fileUsage) {
        return attachmentMapper.selectFileListByUsage(currentScope(), pgmId, refId, fileUsage);
    }

    // 첨부 삭제

    /**
     * 현재 기관·사업장의 파일 한 건을 소프트 삭제한다. 물리 파일은 유지한다.
     * @return 삭제된 파일이 있으면 true
     */
    @Transactional
    public boolean softDeleteFile(Long fileId) {
        HttpServletRequest request = currentRequest();
        TenantScope scope = currentScope();
        String actor = userService.requireCurrentUser(request).userId();
        AttachmentDto file = attachmentMapper.selectFile(scope, fileId);
        if (file == null) return false;
        if (POST_PGM_ID.equals(file.getPgmId()) && EDITOR_USAGE.equals(file.getFileUsage())) {
            if (isDraftRef(file.getRefId()) && !actor.equals(file.getUploaderId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "첨부파일을 찾을 수 없습니다.");
            }
            if (hasPostFileReference(file)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "게시글 본문에서 사용 중인 이미지는 삭제할 수 없습니다.");
            }
        }
        return attachmentMapper.softDeleteFile(scope, fileId, actor, request.getRemoteAddr()) > 0;
    }

    /**
     * 현재 기관·사업장과 pgmId + refId에 속한 파일을 모두 소프트 삭제한다.
     * 물리 파일은 유지한다.
     * @return 삭제된 파일이 있으면 true
     */
    @Transactional
    public boolean softDeleteFilesByRef(String pgmId, String refId) {
        HttpServletRequest request = currentRequest();
        return attachmentMapper.softDeleteFilesByRef(currentScope(), pgmId, refId,
                userService.requireCurrentUser(request).userId(), request.getRemoteAddr()) > 0;
    }

    /**
     * 현재 기관·사업장을 참조 ID로 사용하는 업무의 첨부를 모두 소프트 삭제한다.
     * @return 삭제된 파일이 있으면 true
     */
    @Transactional
    public boolean softDeleteScopeFiles(String pgmId) {
        return softDeleteFilesByRef(pgmId, scopeRef(currentScope()));
    }

    // 내부 처리

    private boolean hasPostFileReference(AttachmentDto file) {
        String fileUrl = "/api/common/files/" + file.getFileId() + "/download";
        if (attachmentMapper.existsPostFileReference(fileUrl, file.getRelativePath())) return true;
        // HTML 문자 참조나 URL 인코딩으로 저장된 이미지도 삭제 전에 확인한다.
        try (var contents = attachmentMapper.selectPostEditorContents()) {
            for (String html : contents) {
                Set<String> paths = editorImagePaths(html);
                if (paths.contains(fileUrl) || paths.contains("/data/" + file.getRelativePath())) return true;
            }
        } catch (IOException exception) {
            throw new IllegalStateException("게시글 이미지 참조를 확인하지 못했습니다.", exception);
        }
        return false;
    }

    private void softDeleteUnreferencedEditorFile(AttachmentDto file, TenantScope scope, String actor, String ip) {
        if (hasPostFileReference(file)) return;
        if (attachmentMapper.softDeleteFile(scope, file.getFileId(), actor, ip) != 1) {
            throw new IllegalStateException("미사용 에디터 이미지 삭제에 실패했습니다.");
        }
    }

    private static Set<String> editorImagePaths(String contentHtml) {
        Set<String> paths = new HashSet<>();
        List<String> invalidSources = new ArrayList<>();
        if (!StringUtils.hasText(contentHtml)) return paths;
        try {
            new ParserDelegator().parse(new StringReader(contentHtml), new HTMLEditorKit.ParserCallback() {
                @Override
                public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                    if (tag != HTML.Tag.IMG) return;
                    Object source = attributes.getAttribute(HTML.Attribute.SRC);
                    if (source == null) return;
                    try {
                        String path = URI.create(source.toString()).getPath();
                        if (path != null) paths.add(path);
                    } catch (IllegalArgumentException exception) {
                        String address = source.toString();
                        if (address.contains("/api/common/files/") || address.contains("/data/")) {
                            invalidSources.add(address);
                        }
                    }
                }
            }, true);
        } catch (IOException exception) {
            throw new IllegalStateException("본문 이미지 참조를 확인하지 못했습니다.", exception);
        }
        if (!invalidSources.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "본문 이미지 주소가 올바르지 않습니다.");
        }
        return paths;
    }

    /**
     * 현재 인증 정보가 없거나 익명 인증인지 확인한다.
     */
    private static boolean isAnonymous() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken;
    }


    /**
     * 게시글·설교는 원본 공개 여부를 확인하고 연혁·목회자는 공개한다.
     * 게시글·설교의 숫자가 아닌 참조는 editor 또는 용도가 NULL인 과거 파일만 공개한다.
     */
    private boolean isPublicRef(TenantScope scope, String pgmId, String refId, String fileUsage) {
        if (!POST_PGM_ID.equals(pgmId) && !SERMON_PGM_ID.equals(pgmId)) {
            return true;
        }
        if (!isNumeric(refId)) {
            if (POST_PGM_ID.equals(pgmId) && refId != null && refId.startsWith("draft-")) {
                return false;
            }
            return fileUsage == null || EDITOR_USAGE.equals(fileUsage);
        }
        if (POST_PGM_ID.equals(pgmId)) {
            return Boolean.FALSE.equals(attachmentMapper.selectPostSecretFlag(scope, refId));
        }
        try {
            return Boolean.FALSE.equals(attachmentMapper.selectSermonSecretFlag(scope, refId));
        } catch (DataAccessException exception) {
            log.warn("[Attachment] 설교 공개 여부 조회에 실패하여 비공개로 처리합니다. refId={}", refId, exception);
            return false;
        }
    }

    /**
     * 참조 ID가 비어 있지 않고 숫자로만 구성됐는지 확인한다.
     */
    private static boolean isNumeric(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 업무 첨부와 에디터 이미지의 공통 물리 파일 저장 및 com_file 등록을 처리한다.
     * 활성 트랜잭션이 필요하며 롤백 시 새로 생성한 파일의 정리를 등록한다.
     */
    private AttachmentDto storeFile(String pgmId, String refId, MultipartFile file,
            String description, String fileUsage) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 비어 있습니다.");
        }
        HttpServletRequest request = currentRequest();
        String actor = userService.requireCurrentUser(request).userId();
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("파일 업로드에는 트랜잭션이 필요합니다.");
        }
        TenantScope scope = currentScope();
        String programDirectory = storageSegment("pgm", pgmId, 50);
        String referenceDirectory = storageSegment("ref", refId, 100);

        try {
            String originalFilename = file.getOriginalFilename();
            if (!StringUtils.hasText(originalFilename)) {
                originalFilename = "unknown";
            }

            String extension = "";
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex > 0) {
                extension = originalFilename.substring(dotIndex);
            }
            if (!extension.isEmpty()) {
                String suffix = extension.substring(1);
                if (!StringUtils.hasText(suffix) || suffix.codePointCount(0, suffix.length()) > 20
                        || suffix.endsWith(".") || suffix.endsWith(" ")
                        || suffix.codePoints().anyMatch(c -> c < 32 || "<>:\"/\\|?*".indexOf(c) >= 0)) {
                    throw new IllegalArgumentException("파일 확장자가 올바르지 않습니다.");
                }
            }
            String storedFileName = UUID.randomUUID().toString() + extension;

            String relativeDir = "tenant-" + scope.tenantId() + "/branch-" + scope.branchId()
                    + "/" + programDirectory
                    + "/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MMdd"))
                    + "/" + referenceDirectory;
            Path dirPath = storageRoot.resolve(relativeDir);

            if (!Files.exists(dirPath)) {
                Files.createDirectories(dirPath);
            }

            Path targetPath = dirPath.resolve(storedFileName);
            Files.createFile(targetPath);
            try {
                registerRollbackCleanup(targetPath);
            } catch (RuntimeException exception) {
                deleteNewFile(targetPath);
                throw exception;
            }
            try (var input = file.getInputStream()) {
                Files.copy(input, targetPath, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException exception) {
                deleteNewFile(targetPath);
                throw exception;
            }

            AttachmentDto attachmentDto = new AttachmentDto();
            attachmentDto.setTenantId(scope.tenantId());
            attachmentDto.setBranchId(scope.branchId());
            attachmentDto.setPgmId(pgmId);
            attachmentDto.setRefId(refId);
            attachmentDto.setOrgFileNm(originalFilename);
            attachmentDto.setStoredFileNm(storedFileName);
            attachmentDto.setFilePath(targetPath.toString().replace('\\', '/'));
            attachmentDto.setRelativePath(relativeDir + "/" + storedFileName);
            attachmentDto.setFileExt(extension.isEmpty() ? null : extension.substring(1));
            attachmentDto.setMimeType(file.getContentType());
            attachmentDto.setFileSize(file.getSize());
            attachmentDto.setDescription(description);
            attachmentDto.setUploaderIp(request.getRemoteAddr());
            attachmentDto.setUploaderId(actor);
            attachmentDto.setInsId(actor);
            attachmentDto.setFileUsage(StringUtils.hasText(fileUsage) ? fileUsage : "attachment");

            attachmentMapper.insertFile(attachmentDto);

            log.info("File uploaded: pgmId={}, refId={}, fileId={}, usage={}",
                    pgmId, refId, attachmentDto.getFileId(), attachmentDto.getFileUsage());
            return attachmentDto;

        } catch (IOException e) {
            log.error("File upload failed: {}", e.getMessage(), e);
            throw new RuntimeException("파일 업로드 중 오류가 발생했습니다.", e);
        }
    }

    /**
     * 트랜잭션 롤백이 확정되면 신규 파일을 삭제하도록 등록한다.
     * 결과가 불확실하면 파일을 유지하고 수동 점검을 위한 로그를 남긴다.
     */
    private static void registerRollbackCleanup(Path path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteNewFile(path);
                } else if (status == STATUS_UNKNOWN) {
                    log.error("File upload transaction outcome unknown; manual reconciliation required: {}", path);
                }
            }
        });
    }

    private static void registerDraftMoveCleanup(Path source, Path target) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    deleteNewFile(source);
                } else if (status == STATUS_ROLLED_BACK) {
                    deleteNewFile(target);
                } else {
                    log.error("Draft attachment transaction outcome unknown; manual reconciliation required: {}", target);
                }
            }
        });
    }

    private static boolean isDraftRef(String refId) {
        return refId != null && refId.matches("draft-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    /**
     * 실패한 업로드의 신규 물리 파일을 정리하고 실패 시 로그를 남긴다.
     */
    private static void deleteNewFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException | SecurityException exception) {
            log.error("Failed to clean up uploaded file: {}", path, exception);
        }
    }

    /**
     * 프로그램 ID 또는 업무 참조 ID를 충돌을 고려한 저장 폴더명으로 변환한다.
     * 안전한 소문자 ID는 그대로 사용하고, 그 외 값에는 인코딩과 해시를 적용한다.
     */
    private static String storageSegment(String prefix, String value, int maxLength) {
        if (!StringUtils.hasText(value) || value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(prefix + " 식별자가 비어 있거나 너무 깁니다.");
        }
        if (value.matches("[a-z0-9][a-z0-9_-]{0,95}")) {
            return prefix + "-" + value;
        }
        String encoded = URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20").replace(".", "%2E").replace("*", "%2A");
        int end = Math.min(encoded.length(), 96);
        while (end > 0 && (encoded.charAt(end - 1) == '%'
                || (end > 1 && encoded.charAt(end - 2) == '%'))) {
            end--;
        }
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
            return prefix + "-" + encoded.substring(0, end).replace('%', '_') + "~" + hash;
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", exception);
        }
    }

    /**
     * 사업장별 단일 업무에서 사용할 기관ID:사업장ID 형태의 참조 ID를 만든다.
     */
    private static String scopeRef(TenantScope scope) {
        return scope.tenantId() + ":" + scope.branchId();
    }

    /**
     * 현재 요청의 기관·사업장 범위를 확인한다.
     */
    private TenantScope currentScope() {
        return tenantDomainService.requireCurrentScope();
    }

    /**
     * 현재 HTTP 요청을 가져온다. 요청이 없으면 오류를 발생시킨다.
     */
    private HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException("사업장 범위를 확인할 HTTP 요청이 없습니다.");
        }
        return attributes.getRequest();
    }

    /**
     * 파일에 기록된 기관·사업장으로 공개 여부 확인에 사용할 범위를 만든다.
     */
    private static TenantScope scope(AttachmentDto file) {
        if (file.getTenantId() == null || file.getBranchId() == null) {
            throw new IllegalStateException("첨부파일의 사업장 범위가 없습니다.");
        }
        return new TenantScope(file.getTenantId(), file.getBranchId());
    }
}