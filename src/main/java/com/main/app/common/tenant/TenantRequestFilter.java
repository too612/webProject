package com.main.app.common.tenant;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.main.app.common.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

public class TenantRequestFilter extends OncePerRequestFilter {
    public static final String REQUEST_SCOPE = TenantRequestFilter.class.getName() + ".scope";
    public static final String SESSION_SCOPE = "auth.tenantScope";
    private static final String SESSION_USER_ID = "userId";

    private final TenantDomainService domains;
    private final ObjectMapper objectMapper;

    public TenantRequestFilter(TenantDomainService domains, ObjectMapper objectMapper) {
        this.domains = domains;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        TenantScope scope;
        try {
            scope = domains.resolve(request.getServerName()).orElse(null);
        } catch (TenantDomainService.InvalidHostnameException exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "도메인 형식이 올바르지 않습니다.");
            return;
        }
        if (scope == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "등록된 도메인이 아닙니다.");
            return;
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object sessionScope = session.getAttribute(SESSION_SCOPE);
            if (sessionScope != null && !scope.equals(sessionScope)) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "현재 사업장에 접근할 수 없습니다.");
                return;
            }
            if (sessionScope == null && session.getAttribute(SESSION_USER_ID) != null) {
                session.invalidate();
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "다시 로그인해 주세요.");
                return;
            }
        }

        request.setAttribute(REQUEST_SCOPE, scope);
        chain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(status, message));
    }
}
