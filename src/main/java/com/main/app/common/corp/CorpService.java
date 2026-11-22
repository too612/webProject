package com.main.app.common.corp;

import com.main.app.common.corp.dto.CorpDto;
import com.main.app.common.tenant.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("commonCorpService")
@RequiredArgsConstructor
public class CorpService {

    private final CorpMapper corpMapper;

    @Transactional(readOnly = true)
    public CorpDto getInfo(TenantScope scope, String sessIp) {
        return corpMapper.selectCorpInfo(scope, sessIp);
    }
}