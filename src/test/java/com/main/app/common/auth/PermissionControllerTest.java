package com.main.app.common.auth;

import com.main.app.common.attachment.AttachmentController;
import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.context.RequestContextService;
import com.main.app.common.exception.ApiExceptionHandler;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.PastorController;
import com.main.app.official.about.pastor.PastorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PermissionControllerTest {
    private final PermissionMapper mapper = mock(PermissionMapper.class);
    private final RequestContextService contexts = mock(RequestContextService.class);
    private final PermissionService service = new PermissionService(mapper, mock(TenantDomainService.class), contexts);
    private final TenantScope scope = new TenantScope(101, 2);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        when(contexts.current()).thenReturn(new RequestContext(scope, "actor", null, null));
        when(mapper.selectActiveUserSeq(scope, "actor")).thenReturn(42L);
        when(mapper.lockScope(scope)).thenReturn(2L);
        mvc = MockMvcBuilders.standaloneSetup(new PermissionController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void authPublicPathStillRequiresAValidatedSessionForPermissionReads() throws Exception {
        when(contexts.current()).thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."));
        mvc.perform(get("/api/auth/permissions/programs/PROGRAM_PASTOR"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void ordinaryUsersCannotReadAuditOrCatalogAndClientScopeCannotElevateThem() throws Exception {
        mvc.perform(get("/api/auth/permissions/history")).andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/permissions/catalog/role")).andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/permissions/users/target/roles/R_ADM_001")
                        .contentType("application/json")
                        .content("{\"active\":true,\"reason\":\"Escalation\",\"tenantId\":999,\"branchId\":999}"))
                .andExpect(status().isForbidden());
        verify(mapper, never()).setUserRole(any(), anyString(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void currentUserWithNoGrantsGetsAnExplicitEmptyActionList() throws Exception {
        mvc.perform(get("/api/auth/permissions/programs/PROGRAM_PASTOR"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.actions").isEmpty())
                .andExpect(jsonPath("$.data.canUpdate").value(false));
    }

    @Test
    void pastorAndItsGenericAttachmentDeletionRejectUnauthorizedWritesBeforeMutation() throws Exception {
        var pastor = mock(PastorService.class);
        var attachments = mock(AttachmentService.class);
        var target = new AttachmentDto();
        target.setPgmId("pastor");
        when(attachments.getFile(42L)).thenReturn(target);
        var controllers = MockMvcBuilders.standaloneSetup(
                        new PastorController(pastor, service), new AttachmentController(attachments, service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        controllers.perform(delete("/api/official/about/pastor/delRemove")).andExpect(status().isForbidden());
        controllers.perform(delete("/api/common/files/42")).andExpect(status().isForbidden());
        verifyNoInteractions(pastor);
        verify(attachments, never()).softDeleteFile(anyLong());
    }
}
