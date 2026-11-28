package com.main.app.official.about.pastor.dto;

import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.MapperContext;
import com.main.app.common.context.RequestContext;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
public class PastorDto {
    private Long tenantId;
    private Long branchId;
    private String corpName;
    private String businessRegistrationNumber;
    private String chiefName;
    private String phoneNumber;
    private String postalCode;
    private String addressLine1;
    private String addressLine2;
    private String introduction;
    private String displayMode;
    private OffsetDateTime updatedAt;
    private List<AttachmentDto> fileList;

/**
 * Service가 업무값과 검증된 서버 컨텍스트를 합쳐 구성하는 등록·수정용 Mapper 입력이다.
 * 클라이언트 요청 DTO와 분리하고 SQL에서는 중첩 경로 없이 각 필드를 참조한다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public static class SaveCommand implements MapperContext {
    private RequestContext context;
    private String corpName;
    private String businessRegistrationNumber;
    private String chiefName;
    private String phoneNumber;
    private String postalCode;
    private String addressLine1;
    private String addressLine2;
    private String introduction;
    private String displayMode;

    @Override
    public RequestContext context() {
        return context;
    }

    public long getCtxTenantId() { return ctxTenantId(); }

    public long getCtxBranchId() { return ctxBranchId(); }

    public String getCtxActorId() { return ctxActorId(); }

    public String getCtxClientIp() { return ctxClientIp(); }

    public String getCtxEmployeeNo() { return ctxEmployeeNo(); }
}

/**
 * 검증된 기관·사업장 범위와 감사정보만 담는 소프트 삭제용 Mapper 입력이다.
 */
public record DeleteCommand(RequestContext context) implements MapperContext {}
}
