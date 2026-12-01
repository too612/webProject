package com.main.app.official.nextgen;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.nextgen.dto.NextgenDepartmentDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/official/nextgen")
@RequiredArgsConstructor
public class NextgenDepartmentController {

    private final NextgenDepartmentService service;

    @GetMapping("/school/department")
    public ApiResponse<NextgenDepartmentDto> getSchoolDepartment() {
        return ApiResponse.ok(service.getSchoolDepartment());
    }

    @GetMapping("/youth/department")
    public ApiResponse<NextgenDepartmentDto> getYouthDepartment() {
        return ApiResponse.ok(service.getYouthDepartment());
    }
}
