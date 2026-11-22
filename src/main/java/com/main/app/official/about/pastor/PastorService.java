package com.main.app.official.about.pastor;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorRequest;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PastorService {

    private static final String PGM_ID = "pastor";

    private final PastorMapper pastorMapper;
    private final AttachmentService fileService;

    @Transactional(readOnly = true)
    public PastorDto getInfo(TenantScope scope) {
        PastorDto profile = pastorMapper.selectProfile(scope);
        if (profile != null) {
            profile.setFileList(fileService.getFileList(PGM_ID, scopeRef(scope)));
        }
        return profile;
    }

    @Transactional
    public void setCreate(TenantScope scope, PastorRequest request, List<MultipartFile> files) {
        prepareDefaults(request);
        String ip = getClientIp();
        int affected = pastorMapper.insertProfile(scope, request, actor(request.getCreatedBy()), ip);
        if (affected == 0) {
            throw new IllegalStateException("사업장 기관 정보를 찾을 수 없거나 비활성 상태입니다.");
        }
        uploadFiles(scope, files, ip);
    }

    @Transactional
    public void setUpdate(TenantScope scope, PastorRequest request, List<MultipartFile> files) {
        prepareDefaults(request);
        String ip = getClientIp();
        int affected = pastorMapper.updateProfile(scope, request, actor(request.getUpdatedBy()), ip);
        if (affected == 0) {
            throw new IllegalStateException("사업장 기관 정보를 찾을 수 없거나 비활성 상태입니다.");
        }

        if (request.getDeletedFileIds() != null) {
            for (Long fileId : request.getDeletedFileIds()) {
                fileService.softDeleteFile(fileId);
            }
        }
        uploadFiles(scope, files, ip);
    }

    @Transactional
    public void delRemove(TenantScope scope, String updatedBy) {
        String actor = actor(updatedBy);
        String refId = scopeRef(scope);
        fileService.softDeleteFilesByRef(PGM_ID, refId);
        if (pastorMapper.softDeleteProfile(scope, actor, getClientIp()) == 0) {
            throw new IllegalStateException("사업장 기관 정보를 찾을 수 없거나 이미 삭제되었습니다.");
        }
        log.info("Pastor profile deleted: tenantId={}, branchId={}, updatedBy={}",
                scope.tenantId(), scope.branchId(), actor);
    }

    private void prepareDefaults(PastorRequest request) {
        if (!StringUtils.hasText(request.getCorpName())) {
            request.setCorpName("기관정보");
        }
        if (!StringUtils.hasText(request.getChiefName())) {
            request.setChiefName("담임목사");
        }
    }

    private void uploadFiles(TenantScope scope, List<MultipartFile> files, String ip) {
        if (files != null && !files.isEmpty()) {
            fileService.uploadFiles(PGM_ID, scopeRef(scope), files, null, ip, "attachment");
        }
    }

    private static String scopeRef(TenantScope scope) {
        return scope.tenantId() + ":" + scope.branchId();
    }

    private static String actor(String value) {
        return StringUtils.hasText(value) ? value : "system";
    }

    private String getClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "127.0.0.1";
        }
        HttpServletRequest request = attributes.getRequest();
        return request.getRemoteAddr();
    }
}
