package com.main.app.official.about.history;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.common.context.RequestContext;
import com.main.app.official.about.history.dto.HistoryRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class HistoryControllerTest {
    @Test
    void resolvesHostAndUsesSessionActorForAllMutations() {
        var service = mock(HistoryService.class);
        var domains = mock(TenantDomainService.class);
        var controller = new HistoryController(service, domains);
        var request = new MockHttpServletRequest();
        request.setServerName("branch.example.test");
        request.setRemoteAddr("192.0.2.1");
        request.getSession().setAttribute("userId", "operator");
        var scope = new TenantScope(101, 2);
        when(domains.requireRequestScope(request)).thenReturn(scope);
        var body = new HistoryRequest();

        controller.getInfo(request);
        controller.setCreate(request, body);
        controller.setUpdate(request, body);
        controller.delRemove(request);

        verify(service).getHistory(scope);
        var context = new RequestContext(scope, "operator", "192.0.2.1", null);
        verify(service).setCreate(context, body);
        verify(service).setUpdate(context, body);
        verify(service).delRemove(context);
    }

    @Test
    void rejectsMutationWithoutAuthenticatedActor() {
        var service = mock(HistoryService.class);
        var controller = new HistoryController(service, mock(TenantDomainService.class));
        assertThatThrownBy(() -> controller.setUpdate(new MockHttpServletRequest(), new HistoryRequest()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("401");
        verifyNoInteractions(service);
    }
}
