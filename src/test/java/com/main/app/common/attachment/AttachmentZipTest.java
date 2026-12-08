package com.main.app.common.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.attachment.dto.AttachmentDto;

class AttachmentZipTest {
    @TempDir Path directory;

    @Test
    void streamsAllFilesWithSafeEntryNames() throws Exception {
        var service = mock(AttachmentService.class);
        var first = file(1L, "../first.txt", Files.writeString(directory.resolve("one"), "first"));
        var second = file(2L, "folder\\second.txt", Files.writeString(directory.resolve("two"), "second"));
        when(service.getFileList("post", "42")).thenReturn(List.of(first, second));

        var response = new AttachmentController(service, mock(com.main.app.common.auth.PermissionService.class)).downloadZip("post", "42");
        var output = new ByteArrayOutputStream();
        response.getBody().writeTo(output);
        try (var zip = new ZipInputStream(new ByteArrayInputStream(output.toByteArray()))) {
            assertThat(zip.getNextEntry().getName()).isEqualTo("1_first.txt");
            assertThat(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("first");
            assertThat(zip.getNextEntry().getName()).isEqualTo("2_second.txt");
            assertThat(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("second");
            assertThat(zip.getNextEntry()).isNull();
        }
    }

    @Test
    void missingFileFailsBeforeStreaming() throws Exception {
        var service = mock(AttachmentService.class);
        when(service.getFileList("post", "42")).thenReturn(List.of(
                file(1L, "first.txt", Files.writeString(directory.resolve("one"), "first")),
                file(2L, "missing.txt", directory.resolve("missing"))));

        assertThatThrownBy(() -> new AttachmentController(service, mock(com.main.app.common.auth.PermissionService.class)).downloadZip("post", "42"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
    }

    private static AttachmentDto file(long id, String name, Path path) {
        var file = new AttachmentDto();
        file.setFileId(id);
        file.setOrgFileNm(name);
        file.setFilePath(path.toString());
        return file;
    }
}
