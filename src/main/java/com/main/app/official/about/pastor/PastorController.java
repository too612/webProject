package com.main.app.official.about.pastor;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorRequest;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/official/about/pastor")
@RequiredArgsConstructor
public class PastorController {

    private final PastorService pastorService;
    private final TenantDomainService tenantDomainService;

    @GetMapping("/getInfo")
    public ApiResponse<PastorDto> getInfo(HttpServletRequest request) {
        return ApiResponse.ok(pastorService.getInfo(scope(request)));
    }

    @PostMapping(value = "/setCreate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> setCreate(
            HttpServletRequest servletRequest,
            @RequestPart("request") PastorRequest request,
            @RequestPart(name = "files", required = false) List<MultipartFile> files) throws Exception {
        pastorService.setCreate(scope(servletRequest), request, files);
        return ApiResponse.ok(null, "담임목사 정보를 등록했습니다.");
    }

    @PutMapping(value = "/setUpdate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> setUpdate(
            HttpServletRequest servletRequest,
            @RequestPart("request") PastorRequest request,
            @RequestPart(name = "files", required = false) List<MultipartFile> files)
            throws Exception {
        pastorService.setUpdate(scope(servletRequest), request, files);
        return ApiResponse.ok(null, "담임목사 정보를 수정했습니다.");
    }

    @DeleteMapping("/delRemove")
    public ApiResponse<Void> delRemove(
            HttpServletRequest servletRequest,
            @RequestParam(required = false) String updatedBy) throws Exception {
        pastorService.delRemove(scope(servletRequest), updatedBy);
        return ApiResponse.ok(null, "담임목사 정보를 삭제했습니다.");
    }

    private TenantScope scope(HttpServletRequest request) {
        return tenantDomainService.requireRequestScope(request);
    }
}
