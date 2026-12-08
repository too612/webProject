package com.main.app.common.corp;

import java.util.Map;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.main.app.common.corp.dto.CorpDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CorpInfoDomainTest {
    @Test
    void corpInfoReturnsTheDomainForTheRequestScope() {
        var scope = new TenantScope(101, 2);
        var mapper = mock(CorpMapper.class);
        var domains = mock(TenantDomainService.class);
        var request = new MockHttpServletRequest();
        var info = new CorpDto();
        info.setCorpName("Church");
        info.setDomainName("church.example");
        when(domains.requireRequestScope(request)).thenReturn(scope);
        when(mapper.selectCorpInfo(eq(scope), anyString())).thenReturn(info);

        var response = new CorpController(new CorpService(mapper), domains).getInfo(request);
        var json = new ObjectMapper().valueToTree(response);

        assertThat(json.path("data").path("corpName").asText()).isEqualTo("Church");
        assertThat(json.path("data").path("domainName").asText()).isEqualTo("church.example");
    }

    @Test
    void mapperSelectsDomainFromTheSameScopedCorpRecord() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/common/corp/CorpMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(CorpMapper.class.getName() + ".selectCorpInfo");
        String sql = statement.getBoundSql(Map.of("scope", new TenantScope(101, 2), "sessIp", "127.0.0.1"))
                .getSql().replaceAll("\\s+", " ");

        assertThat(statement.getResultMaps().getFirst().getType()).isEqualTo(CorpDto.class);
        assertThat(sql).contains("domain_name AS domainName", "FROM com_corp",
                "tenant_id = ?", "branch_id = ?", "is_deleted = FALSE", "is_active = TRUE");
    }
}
