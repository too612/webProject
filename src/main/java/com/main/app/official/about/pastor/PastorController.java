package com.main.app.official.about.pastor;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.auth.PermissionService;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorRequest;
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
    private final PermissionService permissionService;

    /**
     * 현재 요청의 tenant/branch 범위에 등록된 목회자 소개와 첨부파일을 조회한다.
     *
     * @return 조회 결과를 표준 API 응답으로 반환한다.
     */
    @GetMapping("/getInfo")
    public ApiResponse<PastorDto> getInfo() {
        return ApiResponse.ok(pastorService.getInfo());
    }

    /**
     * 프로필을 등록하고 선택적으로 전달된 파일을 공통 첨부 처리에 위임한다.
     * 멀티파트의 {@code request}에는 프로필 JSON, {@code files}에는 파일 바이너리를 담는다.
     *
     * @param request 등록할 프로필 필드
     * @param files   선택 업로드 파일 목록
     * @return 등록 결과를 표준 API 응답으로 반환한다.
     */
    @PostMapping(value = "/setCreate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> setCreate(@RequestPart("request") PastorRequest request, @RequestPart(name = "files", required = false) List<MultipartFile> files) {
        permissionService.requirePermission("PROGRAM_PASTOR", "CREATE");
        pastorService.setCreate(request, files);
        return ApiResponse.ok(null, "담임목사 정보를 등록했습니다.");
    }

    /**
     * 프로필을 수정하고 요청에 포함된 첨부 삭제 대상 및 신규 파일을 처리한다.
     * 멀티파트의 {@code request}에는 수정 필드와 삭제할 파일 ID, {@code files}에는 신규 파일을 담는다.
     *
     * @param request 수정할 프로필 필드와 삭제할 파일 ID
     * @param files   선택 업로드 파일 목록
     * @return 수정 결과를 표준 API 응답으로 반환한다.
     */
    @PutMapping(value = "/setUpdate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> setUpdate(@RequestPart("request") PastorRequest request, @RequestPart(name = "files", required = false) List<MultipartFile> files) {
        permissionService.requirePermission("PROGRAM_PASTOR", "UPDATE");
        pastorService.setUpdate(request, files);
        return ApiResponse.ok(null, "담임목사 정보를 수정했습니다.");
    }

    /**
     * 현재 요청의 tenant/branch 범위에서 목회자 프로필과 연결된 첨부파일을 소프트 삭제한다.
     *
     * @return 삭제 결과를 표준 API 응답으로 반환한다.
     */
    @DeleteMapping("/delRemove")
    public ApiResponse<Void> delRemove() {
        permissionService.requirePermission("PROGRAM_PASTOR", "DELETE");
        pastorService.delRemove();
        return ApiResponse.ok(null, "담임목사 정보를 삭제했습니다.");
    }
}
