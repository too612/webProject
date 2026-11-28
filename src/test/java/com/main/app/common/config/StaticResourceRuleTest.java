package com.main.app.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;

/**
 * /data/** 정적 리소스 노출 규칙 테스트.
 * <p>
 * 공개 사이트가 사용하는 이미지는 그대로 서빙하되, 업로드 문서(PDF·오피스·압축)는 무인증 URL 로 내려가지 않아야 한다.
 */
class StaticResourceRuleTest {

    @Test
    void imageFilesArePublic() {
        assertThat(StaticResourceConfig.isPublicImageFileName("profile.png")).isTrue();
        assertThat(StaticResourceConfig.isPublicImageFileName("history-01.JPG")).isTrue();
        assertThat(StaticResourceConfig.isPublicImageFileName("photo.jpeg")).isTrue();
        assertThat(StaticResourceConfig.isPublicImageFileName("logo.svg")).isTrue();
        assertThat(StaticResourceConfig.isPublicImageFileName("icon.WebP")).isTrue();
    }

    @Test
    void documentsAreNotPublic() {
        assertThat(StaticResourceConfig.isPublicImageFileName("contract.pdf")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName("budget.xlsx")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName("notice.docx")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName("backup.zip")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName("script.js")).isFalse();
    }

    @Test
    void filesWithoutExtensionAreNotPublic() {
        assertThat(StaticResourceConfig.isPublicImageFileName("README")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName(".env")).isFalse();
        assertThat(StaticResourceConfig.isPublicImageFileName(null)).isFalse();
    }

    @Test
    void attachmentPathsFollowScopeAndPublicAccess() {
        var attachments = mock(AttachmentService.class);
        var config = new StaticResourceConfig(attachments);
        var file = new AttachmentDto();
        String path = "post/2026/0101/file.png";
        when(attachments.getFileByRelativePath(path)).thenReturn(file);
        when(attachments.isFileBlocked(file)).thenReturn(true, false);

        assertThat(config.isAllowedDataResource(path)).isFalse();
        assertThat(config.isAllowedDataResource(path)).isTrue();
        assertThat(config.isAllowedDataResource("tenant-2/branch-1/pgm-post/file.png")).isFalse();
    }

    @Test
    void onlyUnregisteredLegacyHistoryAndProfilePathsRemainAccessible() {
        var attachments = mock(AttachmentService.class);
        var config = new StaticResourceConfig(attachments);
        assertThat(config.isAllowedDataResource("history/19870801_1.png")).isTrue();
        assertThat(config.isAllowedDataResource("profile/12345678-1234-1234-1234-123456789abc.png")).isTrue();
        assertThat(config.isAllowedDataResource("history/2026/0101/file.png")).isFalse();
        when(attachments.hasRegisteredRelativePath("history/19870801_1.png")).thenReturn(true);
        assertThat(config.isAllowedDataResource("history/19870801_1.png")).isFalse();
    }
}
