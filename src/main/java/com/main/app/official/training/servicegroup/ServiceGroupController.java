package com.main.app.official.training.servicegroup;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.training.servicegroup.dto.ServiceGroupDto;
import com.main.app.official.training.servicegroup.dto.ServiceGroupRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/official/training/servicegroup")
@RequiredArgsConstructor
public class ServiceGroupController {

    private final ServiceGroupService serviceGroupService;

    @GetMapping
    public ApiResponse<ServiceGroupDto> getInfo() {
        return ApiResponse.ok(serviceGroupService.getInfo());
    }

    @PostMapping
    public ApiResponse<Void> setCreate(@RequestBody ServiceGroupRequest request) {
        serviceGroupService.setCreate(request);
        return ApiResponse.ok(null, "섬기는 공동체 정보를 등록했습니다.");
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> setUpdate(@PathVariable Long id, @RequestBody ServiceGroupRequest request) {
        serviceGroupService.setUpdate(id, request);
        return ApiResponse.ok(null, "섬기는 공동체 정보를 수정했습니다.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delRemove(@PathVariable Long id) {
        serviceGroupService.delRemove(id);
        return ApiResponse.ok(null, "섬기는 공동체 정보를 삭제했습니다.");
    }
}