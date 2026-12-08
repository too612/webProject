package com.main.app.common.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.sql.PreparedStatement;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.cursor.Cursor;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.UrlResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.article.ArticleMapper;
import com.main.app.common.article.ArticleService;
import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.auth.UserService;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.comment.CommentService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

class AttachmentServiceTest {
    private final AttachmentMapper mapper = mock(AttachmentMapper.class);
    private final TenantDomainService domains = mock(TenantDomainService.class);
    private final UserService users = mock(UserService.class);
    private AttachmentService service;
    private final TenantScope scope = new TenantScope(1, 2);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final String testPgmId = "test-" + UUID.randomUUID();
    @TempDir
    private Path testDirectory;

    @BeforeEach
    void setUp() {
        service = new AttachmentService(mapper, domains, users, testDirectory);
        request.setRemoteAddr("192.0.2.15");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(users.requireCurrentUser(request)).thenReturn(new UserDto.CurrentUser(
                7L, "actor", "name", null, null, "A", null, null, null, null, null));
        when(mapper.selectPostEditorContents()).thenAnswer(invocation -> postContents());
    }

    @AfterEach
    void cleanUp() {
        RequestContextHolder.resetRequestAttributes();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void savesNewFilesAndDeletesOnlyWithinTheCurrentReference() {
        List<MultipartFile> files = List.of(file("one.txt"));
        when(mapper.softDeleteFileByRef(scope, "post", "42", 19L, "actor", "192.0.2.15")).thenReturn(1);

        var uploaded = transaction(false).execute(status -> service.saveFiles("post", "42", files, List.of(19L), null));

        assertThat(uploaded).hasSize(1);
        assertThat(uploaded.get(0).getFileUsage()).isEqualTo("attachment");
        verify(mapper).softDeleteFileByRef(scope, "post", "42", 19L, "actor", "192.0.2.15");
        verify(mapper).insertFile(uploaded.get(0));
    }

    @Test
    void rejectsFilesOutsideTheCurrentReferenceBeforeUploading() {
        List<MultipartFile> files = List.of(mock(MultipartFile.class));

        assertThatThrownBy(() -> service.saveFiles("post", "42", files, List.of(19L), null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");

        verify(mapper, never()).insertFile(any());
    }

    @Test
    void emptyChangesAreAccepted() {
        assertThat(service.saveFiles("post", "42", null, null, null)).isEmpty();
    }

    @Test
    void scopeFilesUseTheCurrentTenantAndBranchForEveryOperation() {
        List<MultipartFile> files = List.of(file("one.txt"));
        when(mapper.softDeleteFileByRef(scope, "pastor", "1:2", 19L, "actor", "192.0.2.15")).thenReturn(1);
        when(mapper.softDeleteFilesByRef(scope, "pastor", "1:2", "actor", "192.0.2.15")).thenReturn(1);

        service.getScopeFileList("pastor");
        var uploaded = transaction(false).execute(status -> service.saveScopeFiles("pastor", files, List.of(19L), null));
        assertThat(uploaded).hasSize(1);
        assertThat(service.softDeleteScopeFiles("pastor")).isTrue();

        verify(mapper).selectFileList(scope, "pastor", "1:2");
        verify(mapper).softDeleteFileByRef(scope, "pastor", "1:2", 19L, "actor", "192.0.2.15");
        verify(mapper).softDeleteFilesByRef(scope, "pastor", "1:2", "actor", "192.0.2.15");
        verify(mapper).insertFile(uploaded.get(0));

        var other = new TenantScope(3, 4);
        when(domains.requireCurrentScope()).thenReturn(other);
        service.getScopeFileList("pastor");
        verify(mapper).selectFileList(other, "pastor", "3:4");
    }

    @Test
    void scopeFilesRejectAnIdOutsideTheCurrentReference() {
        List<MultipartFile> files = List.of(mock(MultipartFile.class));
        assertThatThrownBy(() -> service.saveScopeFiles("pastor", files, List.of(19L), null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
        verify(mapper, never()).insertFile(any());
    }

    @Test
    void attachmentLimitCountsRemainingAndNewFiles() {
        when(mapper.selectFileList(scope, "post", "42")).thenReturn(List.of(new AttachmentDto()));
        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.saveFiles("post", "42", List.of(file("new.txt")), null, 1)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("최대 1개");
        verify(mapper, never()).insertFile(any());
    }

    @Test
    void attachmentLimitAllowsReplacementAfterScopedDeletion() {
        when(mapper.softDeleteFileByRef(scope, "post", "42", 19L, "actor", "192.0.2.15")).thenReturn(1);
        when(mapper.selectFileList(scope, "post", "42")).thenReturn(List.of());
        var uploaded = transaction(false).execute(status ->
                service.saveFiles("post", "42", List.of(file("new.txt")), List.of(19L), 1));
        assertThat(uploaded).hasSize(1);
        verify(mapper).insertFile(uploaded.get(0));
    }

    @Test
    void attachmentLimitAllowsMultipleFilesWithinLimit() {
        when(mapper.selectFileList(scope, "post", "42")).thenReturn(List.of());
        var uploaded = transaction(false).execute(status ->
                service.saveFiles("post", "42", List.of(file("one.txt"), file("two.txt")), null, 2));
        assertThat(uploaded).hasSize(2).allMatch(item -> "attachment".equals(item.getFileUsage()));
    }

    @Test
    void invalidAttachmentLimitIsRejected() {
        assertThatThrownBy(() -> service.saveFiles("post", "42", null, null, -1))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("개수 제한");
        verify(mapper, never()).insertFile(any());
    }

    @Test
    void saveContractRejectsInvalidFilesBeforeDeletingExistingAttachments() {
        var invalid = new MockMultipartFile("files", "fake.png", "image/png", "invalid".getBytes());
        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.saveFiles("post", "42", List.of(invalid), List.of(19L), 5, AttachmentFilePolicy.IMAGES)))
                .isInstanceOf(ResponseStatusException.class);
        verify(mapper, never()).softDeleteFileByRef(any(), any(), any(), any(), any(), any());
        verify(mapper, never()).insertFile(any());

        var uploaded = transaction(false).execute(status ->
                service.saveScopeFiles("pastor", List.of(imageFile("valid.png")), null, 1, AttachmentFilePolicy.IMAGES));
        assertThat(uploaded).hasSize(1);
        assertThat(Path.of(uploaded.get(0).getFilePath())).exists();
    }

    @Test
    void editorAndLegacyImmediateUploadKeepTheirOwnUsage() {
        var controller = new AttachmentController(service, mock(com.main.app.common.auth.PermissionService.class));
        var editor = transaction(false).execute(status ->
                controller.uploadFile("post", "temp", imageFile("image.png"), "editor").getBody().getData());
        var legacy = transaction(false).execute(status ->
                controller.uploadFile("history", "history-temp", imageFile("image.png"), "attachment").getBody().getData());
        assertThat(editor.getFileUsage()).isEqualTo("editor");
        assertThat(legacy.getFileUsage()).isEqualTo("attachment");
        assertThat(Path.of(editor.getFilePath())).exists();
        assertThat(Path.of(legacy.getFilePath())).exists();
    }

    @Test
    void immediatePostUploadCannotBypassTheBoardAttachmentLimit() {
        var controller = new AttachmentController(service, mock(com.main.app.common.auth.PermissionService.class));
        for (String usage : List.of("attachment", "other", "")) {
            assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                    controller.uploadFile("post", "42", file("one.txt"), usage)))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("업무 저장");
        }

        verify(mapper, never()).insertFile(any());
    }

    @Test
    void immediatePastorUploadCannotBypassTheAttachmentLimit() {
        for (String usage : List.of("attachment", "other", "")) {
            assertThatThrownBy(() -> service.uploadFile("pastor", "1:2", file("one.txt"), null, usage))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("업무 저장");
        }
        verify(mapper, never()).insertFile(any());
    }

    @Test
    void draftImagesMoveToThePostPathOnCommit() {
        String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
        var saved = transaction(false).execute(status ->
                service.uploadFile("post", draft, imageFile("image.png"), null, "editor"));
        saved.setFileId(44L);
        Path original = Path.of(saved.getFilePath());
        when(mapper.selectDraftEditorFiles(scope, draft, "actor")).thenReturn(List.of(saved));
        when(mapper.attachDraftEditorFile(eq(scope), eq(44L), eq(draft), eq("42"),
                any(), any(), eq("actor"), eq("192.0.2.15"))).thenReturn(1);
        var path = ArgumentCaptor.forClass(String.class);
        var relative = ArgumentCaptor.forClass(String.class);

        transaction(false).executeWithoutResult(status -> service.attachDraftEditorFiles(
                draft, 42L, "<img src='/api/common/files/44/download'>"));

        verify(mapper).attachDraftEditorFile(eq(scope), eq(44L), eq(draft), eq("42"),
                path.capture(), relative.capture(), eq("actor"), eq("192.0.2.15"));
        assertThat(original).doesNotExist();
        assertThat(Path.of(path.getValue())).exists();
        assertThat(relative.getValue()).contains("/ref-42/").doesNotContain(draft);
    }

    @Test
    void draftImageAccessRequiresItsUploader() {
        var image = new AttachmentDto();
        image.setPgmId("post");
        image.setRefId("draft-01234567-89ab-cdef-0123-456789abcdef");
        image.setUploaderId("actor");
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                        .authenticated("actor", null, List.of()));
        assertThat(service.isFileBlocked(image)).isFalse();
        image.setUploaderId("another");
        assertThat(service.isFileBlocked(image)).isTrue();
    }

    @Test
    void onlyBodyImagesAreLinkedAndUnusedDraftsAreSoftDeletedWithoutRemovingTheirFiles() {
        String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
        var kept = transaction(false).execute(status ->
                service.uploadEditorImage("post", draft, imageFile("kept.png"), null));
        var unused = transaction(false).execute(status ->
                service.uploadEditorImage("post", draft, imageFile("unused.png"), null));
        var referenced = transaction(false).execute(status ->
                service.uploadEditorImage("post", draft, imageFile("referenced.png"), null));
        kept.setFileId(44L);
        unused.setFileId(45L);
        referenced.setFileId(46L);
        when(mapper.selectDraftEditorFiles(scope, draft, "actor")).thenReturn(List.of(kept, unused, referenced));
        when(mapper.attachDraftEditorFile(eq(scope), eq(44L), eq(draft), eq("42"),
                any(), any(), eq("actor"), eq("192.0.2.15"))).thenReturn(1);
        when(mapper.softDeleteFile(scope, 45L, "actor", "192.0.2.15")).thenReturn(1);
        when(mapper.existsPostFileReference("/api/common/files/46/download", referenced.getRelativePath()))
                .thenReturn(true);

        transaction(false).executeWithoutResult(status -> service.attachDraftEditorFiles(draft, 42L,
                "<IMG SRC='/api/common/files/44/download?x=1&amp;y=2'>"
                + "<!-- <img src='/api/common/files/45/download'> -->"
                + "<a href='/api/common/files/45/download'>link</a>"));

        assertThat(Path.of(kept.getFilePath())).doesNotExist();
        assertThat(Path.of(unused.getFilePath())).exists();
        assertThat(Path.of(referenced.getFilePath())).exists();
        verify(mapper).softDeleteFile(scope, 45L, "actor", "192.0.2.15");
        verify(mapper, never()).softDeleteFile(eq(scope), eq(46L), any(), any());
        verify(mapper, never()).attachDraftEditorFile(eq(scope), eq(45L), any(), any(), any(), any(), any(), any());
    }

    @Test
    void draftCancellationPreservesReferencesAndRejectsLegacyTemporaryGroups() {
        String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
        var file = new AttachmentDto();
        file.setFileId(44L);
        file.setRelativePath("draft/image.png");
        when(mapper.selectDraftEditorFiles(scope, draft, "actor")).thenReturn(List.of(file));
        when(mapper.existsPostFileReference("/api/common/files/44/download", "draft/image.png"))
                .thenReturn(true);

        transaction(false).executeWithoutResult(status -> service.discardDraftEditorFiles(draft));
        verify(mapper, never()).softDeleteFile(any(), any(), any(), any());
        assertThatThrownBy(() -> service.discardDraftEditorFiles("temp"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void missingDraftImagesFailSavingButAnEmptyBodyCanBeSaved() {
        String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.attachDraftEditorFiles(draft, 42L, "<img src='/api/common/files/44/download'>")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("임시 첨부");
        transaction(false).executeWithoutResult(status ->
                service.attachDraftEditorFiles(draft, 42L, "<p>No images</p>"));
    }

    @Test
    void directEditorDeletionRejectsReferencedImagesAndAnotherUploadersDraft() {
        var file = new AttachmentDto();
        file.setFileId(44L);
        file.setPgmId("post");
        file.setFileUsage("editor");
        file.setRefId("42");
        when(mapper.selectFile(scope, 44L)).thenReturn(file);
        when(mapper.existsPostFileReference("/api/common/files/44/download", null)).thenReturn(true);
        assertThatThrownBy(() -> service.softDeleteFile(44L))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        file.setRefId("draft-01234567-89ab-cdef-0123-456789abcdef");
        file.setUploaderId("another");
        assertThatThrownBy(() -> service.softDeleteFile(44L))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        verify(mapper, never()).softDeleteFile(any(), any(), any(), any());
    }

    @Test
    void encodedBodyReferencesAlsoPreventEditorDeletion() {
        var file = new AttachmentDto();
        file.setFileId(44L);
        file.setPgmId("post");
        file.setFileUsage("editor");
        file.setRefId("42");
        when(mapper.selectFile(scope, 44L)).thenReturn(file);
        when(mapper.selectPostEditorContents()).thenAnswer(invocation ->
                postContents("<img src='/api/common/files/&#52;&#52;/download'>"));

        assertThatThrownBy(() -> service.softDeleteFile(44L))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        verify(mapper, never()).softDeleteFile(any(), any(), any(), any());
    }

    @Test
    void postUpdatePreservesBodyImagesAndSoftDeletesOnlyUnreferencedEditorImages() {
        var kept = new AttachmentDto();
        kept.setFileId(44L);
        var removed = new AttachmentDto();
        removed.setFileId(45L);
        when(mapper.selectFileListByUsage(scope, "post", "42", "editor")).thenReturn(List.of(kept, removed));
        when(mapper.softDeleteFile(scope, 45L, "actor", "192.0.2.15")).thenReturn(1);
        when(mapper.selectPostEditorContents()).thenAnswer(invocation ->
                postContents("<img src='https://example.invalid/photo with spaces.png'>"));

        transaction(false).executeWithoutResult(status ->
                service.reconcilePostEditorFiles(42L, "<img src='/api/common/files/44/download'>"));

        verify(mapper).softDeleteFile(scope, 45L, "actor", "192.0.2.15");
        verify(mapper, never()).softDeleteFile(eq(scope), eq(44L), any(), any());
    }

    @Test
    void rollbackPreservesDraftAndRemovesTheCopiedFile() {
        String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
        var saved = transaction(false).execute(status ->
                service.uploadFile("post", draft, imageFile("image.png"), null, "editor"));
        saved.setFileId(44L);
        Path original = Path.of(saved.getFilePath());
        when(mapper.selectDraftEditorFiles(scope, draft, "actor")).thenReturn(List.of(saved));
        when(mapper.attachDraftEditorFile(eq(scope), eq(44L), eq(draft), eq("42"),
                any(), any(), eq("actor"), eq("192.0.2.15"))).thenReturn(1);
        var path = ArgumentCaptor.forClass(String.class);

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status -> {
            service.attachDraftEditorFiles(draft, 42L, "<img src='/api/common/files/44/download'>");
            throw new IllegalStateException("업무 저장 실패");
        })).isInstanceOf(IllegalStateException.class);

        verify(mapper).attachDraftEditorFile(eq(scope), eq(44L), eq(draft), eq("42"),
                path.capture(), any(), eq("actor"), eq("192.0.2.15"));
        assertThat(original).exists();
        assertThat(Path.of(path.getValue())).doesNotExist();
    }

    @Test
    void filePolicyRejectsSpoofedAndOversizedImages() {
        var spoofed = new MockMultipartFile("files", "fake.png", "image/png", "not an image".getBytes());
        var truncated = new MockMultipartFile("files", "truncated.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
        var oversized = mock(MultipartFile.class);
        when(oversized.getSize()).thenReturn(AttachmentFilePolicy.MAX_FILE_SIZE + 1);
        assertThatThrownBy(() -> service.validateFiles(List.of(spoofed), AttachmentFilePolicy.IMAGES))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
        assertThatThrownBy(() -> service.validateFiles(List.of(truncated), AttachmentFilePolicy.IMAGES))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
        assertThatThrownBy(() -> service.validateFiles(List.of(oversized), AttachmentFilePolicy.IMAGES))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("413");
        service.validateFiles(List.of(imageFile("photo.PNG")), AttachmentFilePolicy.IMAGES);
    }

    @Test
    void sermonFlagQueryFailureRemainsNonPublic() {
        var sermon = new AttachmentDto();
        sermon.setTenantId(1L);
        sermon.setBranchId(2L);
        sermon.setPgmId("sermon");
        sermon.setRefId("42");
        sermon.setFileUsage("attachment");
        when(mapper.selectSermonSecretFlag(scope, "42"))
                .thenThrow(new DataAccessResourceFailureException("query failed"));

        assertThat(service.isPubliclyDownloadable(sermon)).isFalse();
    }

    @Test
    void forgedSingleImageLimitCannotSaveTwoFilesThroughArticleService() {
        var articleMapper = mock(ArticleMapper.class);
        var articles = new ArticleService(articleMapper, mock(PasswordEncoder.class), service,
                mock(CommentService.class), Map.of(), domains, users, request);
        var post = new ArticleRequest();
        post.setArticleId(42L);
        post.setMenuKey("SINGLE_IMAGE");
        post.setTemplateCode("SINGLE_IMAGE");
        post.setAttachmentMaxFiles(100);
        post.setFiles(List.of(imageFile("one.png"), imageFile("two.png")));
        when(mapper.selectFileList(scope, "post", "42")).thenReturn(List.of());

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status -> articles.save(post)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("최대 1개");
        verify(mapper, never()).insertFile(any());
    }

    @Test
    void rollbackRemovesAllNewFilesButKeepsExistingFiles() throws IOException {
        Files.createDirectories(testDirectory);
        Path existing = Files.writeString(testDirectory.resolve("existing.txt"), "existing");
        List<Path> created = new ArrayList<>();
        var transaction = transaction(false);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            var uploaded = service.saveFiles(testPgmId, "42", List.of(file("one.txt"), file("two.txt")), null, null);
            uploaded.forEach(item -> created.add(Path.of(item.getFilePath())));
            assertThat(created).allMatch(Files::exists);
            throw new IllegalStateException("업무 저장 실패");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(created).hasSize(2).noneMatch(Files::exists);
        assertThat(existing).exists().hasContent("existing");
    }

    @Test
    void successfulCommitKeepsNewFile() throws IOException {
        var transaction = transaction(false);
        var saved = transaction.execute(status -> service.uploadFile(testPgmId, "42", file("one.txt"), null, "attachment"));

        assertThat(saved).isNotNull();
        assertThat(Path.of(saved.getFilePath())).exists().hasContent("content");
        assertThat(new UrlResource("file:" + saved.getFilePath())
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("content");
    }

    @Test
    void pathAndInsertBindingsFollowDateThenReference() throws Exception {
        LocalDate before = LocalDate.now();
        var saved = transaction(false).execute(status ->
                service.uploadFile("gen_4121", "xxxx-xxxx", file("one.txt"), null, "attachment"));
        LocalDate after = LocalDate.now();

        assertThat(saved).isNotNull();
        String[] parts = saved.getRelativePath().split("/");
        assertThat(parts).hasSize(7);
        assertThat(parts[0]).isEqualTo("tenant-1");
        assertThat(parts[1]).isEqualTo("branch-2");
        assertThat(parts[2]).isEqualTo("pgm-gen_4121");
        LocalDate date = LocalDate.parse(parts[3] + "-" + parts[4].substring(0, 2) + "-" + parts[4].substring(2));
        assertThat(date).isBetween(before, after);
        assertThat(parts[5]).isEqualTo("ref-xxxx-xxxx");
        assertThat(parts[6]).matches("[0-9a-f-]{36}\\.txt");
        assertThat(Path.of(saved.getFilePath())).isEqualTo(testDirectory.resolve(saved.getRelativePath()));
        assertThat(saved.getRefId()).isEqualTo("xxxx-xxxx");
        verify(mapper).insertFile(saved);

        var configuration = new Configuration();
        String resource = "mapper/common/attachment/AttachmentMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(AttachmentMapper.class.getName() + ".insertFile");
        var jdbc = mock(PreparedStatement.class);
        configuration.newParameterHandler(statement, saved, statement.getBoundSql(saved)).setParameters(jdbc);
        verify(jdbc).setString(7, saved.getFilePath());
        verify(jdbc).setString(8, saved.getRelativePath());
    }

    @Test
    void pathSeparatesScopesAndEscapesUnsafeReferenceValues() throws IOException {
        var first = transaction(false).execute(status ->
                service.uploadFile("GEN", "../a\\b", file("one.txt"), null, "attachment"));
        when(domains.requireCurrentScope()).thenReturn(new TenantScope(3, 4));
        var second = transaction(false).execute(status ->
                service.uploadFile("gen", "../a\\b", file("two.txt"), null, "attachment"));

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(first.getRelativePath()).startsWith("tenant-1/branch-2/pgm-GEN~");
        assertThat(first.getRelativePath()).contains("/ref-_2E_2E_2Fa_5Cb~");
        assertThat(second.getRelativePath()).startsWith("tenant-3/branch-4/pgm-gen/");
        assertThat(Path.of(first.getFilePath()).normalize()).startsWith(testDirectory);
        assertThat(Path.of(second.getFilePath()).normalize()).startsWith(testDirectory);
        assertThat(new UrlResource("file:" + first.getFilePath())
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("content");
        assertThat(first.getRefId()).isEqualTo("../a\\b");
    }

    @Test
    void longAndCaseDistinctKeysHavePortableDistinctFolders() {
        var longKey = "가".repeat(100);
        var first = transaction(false).execute(status ->
                service.uploadFile("gen", "Request", file("one.txt"), null, "attachment"));
        var second = transaction(false).execute(status ->
                service.uploadFile("gen", "request", file("two.txt"), null, "attachment"));
        var third = transaction(false).execute(status ->
                service.uploadFile("gen", longKey, file("three.txt"), null, "attachment"));

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(third).isNotNull();
        String firstFolder = first.getRelativePath().split("/")[5];
        String secondFolder = second.getRelativePath().split("/")[5];
        String longFolder = third.getRelativePath().split("/")[5];
        assertThat(firstFolder).isNotEqualToIgnoringCase(secondFolder);
        assertThat(longFolder).startsWith("ref-_EA_B0_80").hasSizeLessThan(255);
        assertThat(third.getRefId()).isEqualTo(longKey);
    }

    @Test
    void scopeAndTemporaryReferencesUseTheirActualKeys() throws IOException {
        var scopeFiles = transaction(false).execute(status ->
                service.saveScopeFiles("pastor", List.of(file("one.txt")), null, null));
        var temporary = transaction(false).execute(status ->
                service.uploadFile("post", "temp", imageFile("two.png"), null, "editor"));

        assertThat(scopeFiles).hasSize(1);
        assertThat(scopeFiles.get(0).getRelativePath()).contains("/ref-1_3A2~");
        assertThat(new UrlResource("file:" + scopeFiles.get(0).getFilePath())
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("content");
        assertThat(temporary).isNotNull();
        assertThat(temporary.getRelativePath()).contains("/ref-temp/");
        assertThat(temporary.getRefId()).isEqualTo("temp");
    }

    @Test
    void softDeleteKeepsTheFileAtItsStoredPath() {
        var saved = transaction(false).execute(status ->
                service.uploadFile("gen_4121", "xxxx-xxxx", file("one.txt"), null, "attachment"));
        assertThat(saved).isNotNull();
        when(mapper.softDeleteFile(scope, 14L, "actor", "192.0.2.15")).thenReturn(1);
        when(mapper.selectFile(scope, 14L)).thenReturn(saved);

        assertThat(service.softDeleteFile(14L)).isTrue();
        assertThat(Path.of(saved.getFilePath())).exists();
    }

    @Test
    void rejectsBlankIdentifiersAndUnsafeExtensionsBeforeCreatingFiles() {
        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.uploadFile("gen", " ", file("one.txt"), null, "attachment")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.uploadFile("gen", "42", file("name.x\\bad"), null, "attachment")))
                .isInstanceOf(IllegalArgumentException.class);
        try (var paths = Files.list(testDirectory)) {
            assertThat(paths.toList()).isEmpty();
        } catch (IOException exception) {
            throw new java.io.UncheckedIOException(exception);
        }
    }

    @Test
    void legacyStoredPathStillDownloads() throws IOException {
        Path legacy = testDirectory.resolve("pastor").resolve("2025").resolve("0101").resolve("old.txt");
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, "legacy");
        var file = new AttachmentDto();
        file.setTenantId(1L);
        file.setBranchId(2L);
        file.setPgmId("pastor");
        file.setRefId("1:2");
        file.setOrgFileNm("old.txt");
        file.setFilePath(legacy.toString());
        when(mapper.selectFile(scope, 14L)).thenReturn(file);

        var response = new AttachmentController(service, mock(com.main.app.common.auth.PermissionService.class)).downloadFile(14L);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("legacy");
    }

    @Test
    void confirmedCommitFailureRemovesNewFile() {
        List<Path> created = new ArrayList<>();

        assertThatThrownBy(() -> transaction(true).executeWithoutResult(status -> {
            var saved = service.uploadFile(testPgmId, "42", file("one.txt"), null, "attachment");
            created.add(Path.of(saved.getFilePath()));
        })).isInstanceOf(TransactionSystemException.class);

        assertThat(created).hasSize(1).noneMatch(Files::exists);
    }

    @Test
    void databaseFailureDuringMultipleUploadsRemovesEveryNewFile() {
        List<Path> created = new ArrayList<>();
        doAnswer(invocation -> {
            AttachmentDto dto = invocation.getArgument(0);
            created.add(Path.of(dto.getFilePath()));
            if (created.size() == 2) {
                throw new IllegalStateException("DB 저장 실패");
            }
            return 1;
        }).when(mapper).insertFile(any());

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(status ->
                service.saveFiles(testPgmId, "42", List.of(file("one.txt"), file("two.txt")), null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB 저장 실패");

        assertThat(created).hasSize(2).noneMatch(Files::exists);
    }

    @Test
    void failedCopyRemovesPartialFileOnRollback() throws IOException {
        MultipartFile broken = mock(MultipartFile.class);
        when(broken.getOriginalFilename()).thenReturn("broken.txt");
        when(broken.getInputStream()).thenReturn(new InputStream() {
            private boolean first = true;

            @Override
            public int read() throws IOException {
                if (first) {
                    first = false;
                    return 'x';
                }
                throw new IOException("copy failed");
            }
        });

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(
                status -> service.uploadFile(testPgmId, "42", broken, null, "attachment")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("파일 업로드 중 오류");

        try (var paths = Files.walk(testDirectory)) {
            assertThat(paths.filter(Files::isRegularFile).toList()).isEmpty();
        }
    }

    @Test
    void uploadRequiresAnActiveTransaction() {
        assertThatThrownBy(() -> service.uploadFile(testPgmId, "42", file("one.txt"), null, "attachment"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("트랜잭션");
        try (var paths = Files.list(testDirectory)) {
            assertThat(paths.toList()).isEmpty();
        } catch (IOException exception) {
            throw new java.io.UncheckedIOException(exception);
        }
    }

    private static Cursor<String> postContents(String... html) {
        Cursor<String> cursor = mock();
        when(cursor.iterator()).thenReturn(List.of(html).iterator());
        return cursor;
    }

    private static MockMultipartFile file(String name) {
        return new MockMultipartFile("files", name, "text/plain", "content".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static MockMultipartFile imageFile(String name) {
        try (var output = new java.io.ByteArrayOutputStream()) {
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB),
                    "png", output);
            return new MockMultipartFile("files", name, "image/png", output.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static TransactionTemplate transaction(boolean failCommit) {
        var manager = new AbstractPlatformTransactionManager() {
            @Override
            protected Object doGetTransaction() { return new Object(); }

            @Override
            protected void doBegin(Object transaction, TransactionDefinition definition) {}

            @Override
            protected void doCommit(DefaultTransactionStatus status) {
                if (failCommit) {
                    throw new TransactionSystemException("commit failed");
                }
            }

            @Override
            protected void doRollback(DefaultTransactionStatus status) {}
        };
        manager.setRollbackOnCommitFailure(true);
        return new TransactionTemplate(manager);
    }

    @Test
    void referenceDeletionBindsScopeAndGroupToTheUpdate() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/common/attachment/AttachmentMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(AttachmentMapper.class.getName() + ".softDeleteFileByRef");
        var params = Map.of("scope", scope, "pgmId", "post", "refId", "42", "fileId", 19L,
                "actor", "actor", "ip", "192.0.2.15");
        var boundSql = statement.getBoundSql(params);
        var jdbc = mock(PreparedStatement.class);
        configuration.newParameterHandler(statement, params, boundSql).setParameters(jdbc);

        assertThat(boundSql.getSql()).contains("tenant_id = ?", "branch_id = ?", "pgm_id = ?",
                "ref_id = ?", "file_id = ?", "is_deleted = FALSE");
        verify(jdbc).setLong(4, 1L);
        verify(jdbc).setLong(5, 2L);
        verify(jdbc).setString(6, "post");
        verify(jdbc).setString(7, "42");
        verify(jdbc).setLong(8, 19L);
    }
}
