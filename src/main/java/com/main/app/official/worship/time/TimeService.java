package com.main.app.official.worship.time;

import com.main.app.official.worship.time.dto.TimeDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service("officialWorshipTimeService")
@RequiredArgsConstructor
public class TimeService {

    private final TimeMapper timeMapper;
    private final TenantDomainService tenantDomains;

    @Transactional(readOnly = true)
    public List<TimeDto> getTimeItems() {
        return timeMapper.selectTimeItems(tenantDomains.requireCurrentScope());
    }

    /**
     * 예배시간 전체 저장 (전체 교체)
     */
    @Transactional
    public void setCreate(List<TimeDto> items, String actor, String ip) {
        saveInternal(items, actor, ip);
    }

    @Transactional
    public void setUpdate(List<TimeDto> items, String actor, String ip) {
        saveInternal(items, actor, ip);
    }

    private void saveInternal(List<TimeDto> items, String actor, String ip) {
        TenantScope scope = lockScope(actor);
        timeMapper.deleteAllItems(scope, actor, ip);
        if (items == null || items.isEmpty()) {
            return;
        }
        int order = 0;
        for (TimeDto item : items) {
            item.setOrderNo(item.getOrderNo() != null ? item.getOrderNo() : ++order);
            if (timeMapper.insertItem(scope, item, actor, ip) != 1) {
                throw new IllegalStateException("예배시간 정보를 저장하지 못했습니다.");
            }
        }
    }

    @Transactional
    public void delRemove(String actor, String ip) {
        TenantScope scope = lockScope(actor);
        timeMapper.deleteAllItems(scope, actor, ip);
    }

    private TenantScope lockScope(String actor) {
        if (actor == null || actor.isBlank() || actor.length() > 50) {
            throw new IllegalArgumentException("예배시간 변경 작업자를 확인할 수 없습니다.");
        }
        TenantScope scope = tenantDomains.requireCurrentScope();
        if (timeMapper.lockScope(scope) == null) {
            throw new IllegalStateException("활성 사업장 정보를 찾을 수 없습니다.");
        }
        return scope;
    }
}

