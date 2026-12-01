package com.main.app.official.nextgen;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.official.nextgen.dto.NextgenDepartmentDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NextgenDepartmentService {
    private final NextgenDepartmentMapper mapper;
    private final TenantDomainService tenantDomains;

    public NextgenDepartmentDto getSchoolDepartment() {
        return mapper.selectDepartment(tenantDomains.requireCurrentScope(), "어린이공동체");
    }

    public NextgenDepartmentDto getYouthDepartment() {
        return mapper.selectDepartment(tenantDomains.requireCurrentScope(), "청소년공동체");
    }
}
