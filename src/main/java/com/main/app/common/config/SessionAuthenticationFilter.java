package com.main.app.common.config;

import com.main.app.common.auth.PermissionService;
import com.main.app.common.auth.UserMapper;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.ObjectMapper;

/**
 * 세션에 저장된 사용자 정보로 Spring Security 인증 정보를 복원한다.
 * <p>
 * 계정 상태와 서비스 접근 권한은 요청마다 확인하며 역할은 설정된 주기로 갱신한다.
 */
@Slf4j
@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private static final String SESSION_USER_ID_KEY = "userId";
    private static final String SESSION_VALIDATED_AT_KEY = "auth.validatedAt";
    private static final String SESSION_ROLES_KEY = "auth.roles";
    public static final String REQUEST_USER = SessionAuthenticationFilter.class.getName() + ".user";

    private final UserMapper userMapper;
    private final PermissionService permissionService;
    private final TenantDomainService tenantDomains;
    private final ObjectMapper objectMapper;
    private final long revalidateMillis;

    public SessionAuthenticationFilter(UserMapper userMapper,
            PermissionService permissionService,
            TenantDomainService tenantDomains,
            ObjectMapper objectMapper,
            @Value("${app.security.session.revalidate-ms:60000}") long revalidateMillis) {
        this.userMapper = userMapper;
        this.permissionService = permissionService;
        this.tenantDomains = tenantDomains;
        this.objectMapper = objectMapper;
        this.revalidateMillis = Math.max(0, revalidateMillis);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        TenantScope scope = null;
        if (session != null) {
            Object storedScope = session.getAttribute(TenantRequestFilter.SESSION_SCOPE);
            if (storedScope != null) {
                try {
                    scope = tenantDomains.requireRequestScope(request);
                } catch (TenantDomainService.UnmappedDomainException exception) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, "현재 사업장에 접근할 수 없습니다.");
                    return;
                } catch (RuntimeException exception) {
                    log.warn("[Security] 세션 사업장 확인에 실패했습니다.", exception);
                    writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "사업장 확인에 실패했습니다.");
                    return;
                }
                if (!scope.equals(storedScope)) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, "현재 사업장에 접근할 수 없습니다.");
                    return;
                }
                request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, scope);
            } else if (session.getAttribute(SESSION_USER_ID_KEY) != null
                    || session.getAttribute("auth.findId.code") != null
                    || session.getAttribute("auth.findPassword.code") != null
                    || session.getAttribute("auth.findPassword.verified") != null) {
                session.invalidate();
                session = null;
            }
        }
        Object userId = session == null ? null : session.getAttribute(SESSION_USER_ID_KEY);
        if (userId != null) {
            String userIdValue = String.valueOf(userId);
            UserDto user;
            try {
                user = validateSession(session, scope, userIdValue);
            } catch (RuntimeException exception) {
                log.warn("[Security] 세션 유효성 재검증에 실패했습니다. userId={}", userIdValue, exception);
                writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "로그인 상태를 확인하지 못했습니다.");
                return;
            }
            if (user != null) {
                request.setAttribute(REQUEST_USER, user);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userIdValue,
                        null,
                        resolveAuthorities(session, user));
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            } else {
                SecurityContextHolder.clearContext();
            }
        } else {
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(status, message));
    }

    /**
     * 세션 사용자가 아직 유효한지 재검증한다.
     *
     * @return null 이면 세션을 폐기했으므로 인증 정보를 만들지 않는다.
     */
    private UserDto validateSession(HttpSession session, TenantScope scope, String userId) {
        UserDto user = userMapper.selectUserByUserId(scope, userId);
        if (user == null || !user.isAccountUsable()) {
            log.info("[AuthDiagnostic] event=session-invalidated reason=account-inactive userFound={}", user != null);
            session.invalidate();
            return null;
        }
        long now = System.currentTimeMillis();
        Object validatedAt = session.getAttribute(SESSION_VALIDATED_AT_KEY);
        if (!(validatedAt instanceof Long lastValidatedAt) || now - lastValidatedAt >= revalidateMillis) {
            session.setAttribute(SESSION_ROLES_KEY, permissionService.getUserRoleIds(scope, userId));
            session.setAttribute(SESSION_VALIDATED_AT_KEY, now);
        }
        return user;
    }

    /**
     * 세션에 캐시된 역할 ID 를 ROLE_ 접두어 권한으로 변환한다.
     */
    private List<GrantedAuthority> resolveAuthorities(HttpSession session, UserDto user) {
        Object roles = session.getAttribute(SESSION_ROLES_KEY);
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roles instanceof List<?> roleIds) {
            for (Object roleId : roleIds) {
                if (roleId == null) continue;
                String value = String.valueOf(roleId).trim();
                if (!value.isEmpty()) authorities.add(new SimpleGrantedAuthority("ROLE_" + value));
            }
        }
        user.serviceAccess().forEach((service, allowed) -> {
            if (allowed) authorities.add(new SimpleGrantedAuthority("SERVICE_" + service.toUpperCase(java.util.Locale.ROOT)));
        });
        return authorities;
    }
}
