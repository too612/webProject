package com.main.app.official.about.pastor;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.AttachmentFilePolicy;
import com.main.app.common.context.RequestContext;
import com.main.app.common.context.RequestContextService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorDto.DeleteCommand;
import com.main.app.official.about.pastor.dto.PastorDto.SaveCommand;
import com.main.app.official.about.pastor.dto.PastorRequest;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PastorService {

    private static final String PGM_ID = "pastor";

    private final PastorMapper pastorMapper;
    private final AttachmentService fileService;
    private final RequestContextService requestContextService;

    /**
     * 현재 요청의 기관·사업장 범위에서 목회자 소개를 조회한다.
     * @return 프로필과 첨부 목록, 등록된 프로필이 없으면 null
     */
    @Transactional(readOnly = true)
    public PastorDto getInfo() {
        TenantScope scope = requestContextService.scope();
        PastorDto profile = pastorMapper.selectProfile(scope);
        if (profile != null) {
            profile.setFileList(fileService.getScopeFileList(PGM_ID));
        }
        return profile;
    }

    /**
     * 요청의 프로필을 등록하고 선택한 파일을 공통 첨부 서비스에 저장한다.
     * @param request 클라이언트가 입력한 프로필
     * @param files 신규 첨부파일 목록
     */
    @Transactional
    public void setCreate(PastorRequest request, List<MultipartFile> files) {
        RequestContext context = requestContextService.current();
        SaveCommand command = new SaveCommand();
        command.setContext(context);
        command.setCorpName(StringUtils.hasText(request.getCorpName()) ? request.getCorpName() : "기관정보");
        command.setBusinessRegistrationNumber(request.getBusinessRegistrationNumber());
        command.setChiefName(StringUtils.hasText(request.getChiefName()) ? request.getChiefName() : "담임목사");
        command.setPhoneNumber(request.getPhoneNumber());
        command.setPostalCode(request.getPostalCode());
        command.setAddressLine1(request.getAddressLine1());
        command.setAddressLine2(request.getAddressLine2());
        command.setIntroduction(request.getIntroduction());
        command.setDisplayMode(validatedDisplayMode(request));
        int affected = pastorMapper.insertProfile(command);
        if (affected == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 등록된 프로필이거나 현재 등록할 수 없는 사업장입니다.");
        }
        fileService.saveScopeFiles(PGM_ID, files, null, attachmentLimit(request), AttachmentFilePolicy.IMAGES);
    }

    /**
     * 프로필을 수정하고 소유권을 확인한 첨부 삭제와 신규 파일 저장을 처리한다.
     * @param request 수정할 프로필과 삭제할 첨부 ID
     * @param files 신규 첨부파일 목록
     */
    @Transactional
    public void setUpdate(PastorRequest request, List<MultipartFile> files) {
        RequestContext context = requestContextService.current();
        SaveCommand command = new SaveCommand();
        command.setContext(context);
        command.setCorpName(StringUtils.hasText(request.getCorpName()) ? request.getCorpName() : "기관정보");
        command.setBusinessRegistrationNumber(request.getBusinessRegistrationNumber());
        command.setChiefName(StringUtils.hasText(request.getChiefName()) ? request.getChiefName() : "담임목사");
        command.setPhoneNumber(request.getPhoneNumber());
        command.setPostalCode(request.getPostalCode());
        command.setAddressLine1(request.getAddressLine1());
        command.setAddressLine2(request.getAddressLine2());
        command.setIntroduction(request.getIntroduction());
        command.setDisplayMode(validatedDisplayMode(request));
        int affected = pastorMapper.updateProfile(command);
        if (affected == 0) {
            throw new IllegalStateException("사업장 기관 정보를 찾을 수 없거나 비활성 상태입니다.");
        }

        fileService.saveScopeFiles(PGM_ID, files, request.getDeletedFileIds(), attachmentLimit(request), AttachmentFilePolicy.IMAGES);
    }

    private int attachmentLimit(PastorRequest request) {
        return request.getAttachmentMaxFiles() == null ? 1 : Math.min(request.getAttachmentMaxFiles(), 1);
    }

    private String validatedDisplayMode(PastorRequest request) {
        String mode = request.getDisplayMode();
        if (mode != null && !mode.equals("single-image") && !mode.equals("split-editor-image")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 노출 방식입니다.");
        }
        return mode;
    }

    /**
     * 현재 범위의 프로필과 연결된 첨부 메타데이터를 소프트 삭제한다.
     */
    @Transactional
    public void delRemove() {
        RequestContext context = requestContextService.current();
        DeleteCommand command = new DeleteCommand(context);
        if (pastorMapper.softDeleteProfile(command) == 0) {
            throw new IllegalStateException("사업장 기관 정보를 찾을 수 없거나 이미 삭제되었습니다.");
        }
        fileService.softDeleteScopeFiles(PGM_ID);
        log.info("Pastor profile deleted: tenantId={}, branchId={}, updatedBy={}",
                context.scope().tenantId(), context.scope().branchId(), context.actorId());
    }
}
