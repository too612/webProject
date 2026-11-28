package com.main.app.common.config;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import com.main.app.common.attachment.AttachmentService;

/**
 * 업로드 파일(/data/**) 정적 서빙 설정.
 * <p>
 * 공통 첨부 이미지는 기관 범위와 첨부 공개 정책을 확인한다.
 * 별도 저장 방식인 인사 사진과 기존 연혁의 고정 경로는 기존 동작을 유지한다.
 */
@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    private final AttachmentService attachments;

    public StaticResourceConfig(AttachmentService attachments) {
        this.attachments = attachments;
    }

    private static final Set<String> PUBLIC_IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/data/**")
                .addResourceLocations("file:./data/")
                .setCacheControl(CacheControl.noStore())
                .resourceChain(false)
                .addResolver(new PublicImageResourceResolver());
    }

    boolean isAllowedDataResource(String resourcePath) {
        var file = attachments.getFileByRelativePath(resourcePath);
        if (file != null) {
            return !attachments.isFileBlocked(file);
        }
        if (attachments.hasRegisteredRelativePath(resourcePath)) {
            return false;
        }
        return resourcePath.matches("profile/[0-9a-fA-F-]{36}\\.(?i:jpg|png)")
                || resourcePath.matches("history/[^/\\\\]+");
    }

    /**
     * 이미지 확장자가 아닌 리소스는 존재하더라도 404 로 응답한다.
     */
    private class PublicImageResourceResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource resource = super.getResource(resourcePath, location);
            if (resource == null) {
                return null;
            }
            return isPublicImageFileName(resource.getFilename()) && isAllowedDataResource(resourcePath)
                    ? resource : null;
        }
    }

    /**
     * 파일명이 공개해도 되는 이미지 확장자인지 확인한다.
     * <p>
     * 문서(PDF·오피스·압축)는 무인증 URL 로 노출하지 않고, 인증이 필요한 다운로드 API 로만 제공한다.
     */
    static boolean isPublicImageFileName(String filename) {
        if (filename == null) {
            return false;
        }

        int extensionIndex = filename.lastIndexOf('.');
        if (extensionIndex < 0) {
            return false;
        }

        String extension = filename.substring(extensionIndex + 1).toLowerCase(Locale.ROOT);
        return PUBLIC_IMAGE_EXTENSIONS.contains(extension);
    }
}
