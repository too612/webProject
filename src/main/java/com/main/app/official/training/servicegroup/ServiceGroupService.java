package com.main.app.official.training.servicegroup;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.official.training.servicegroup.dto.ServiceGroupDto;
import com.main.app.official.training.servicegroup.dto.ServiceGroupRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ServiceGroupService {

    private final ServiceGroupMapper serviceGroupMapper;
    private final TenantDomainService tenantDomains;

    /** 현재 요청 범위의 섬기는 공동체와 하위 부서 정보를 조회한다. */
    @Transactional(readOnly = true)
    public ServiceGroupDto getInfo() {
        return serviceGroupMapper.selectServiceGroup(tenantDomains.requireCurrentScope());
    }

    @Transactional
    public void setCreate(ServiceGroupRequest request) {
        int result = serviceGroupMapper.insertServiceGroup(request);
        if (result != 1) {
            throw new IllegalStateException("섬기는 공동체 정보 등록에 실패했습니다.");
        }
    }

    @Transactional
    public void setUpdate(Long id, ServiceGroupRequest request) {
        int result = serviceGroupMapper.updateServiceGroup(id, request);
        if (result != 1) {
            throw new IllegalStateException("섬기는 공동체 정보 수정에 실패했습니다.");
        }
    }

    @Transactional
    public void delRemove(Long id) {
        int result = serviceGroupMapper.deleteServiceGroup(id);
        if (result != 1) {
            throw new IllegalStateException("섬기는 공동체 정보 삭제에 실패했습니다.");
        }
    }
}