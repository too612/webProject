package com.main.app.common.context;

import com.main.app.common.context.RequestContextMapper.ContextUser;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RequestContextService {

    private static final String CONTEXT_USER_ATTRIBUTE = RequestContextService.class.getName() + ".contextUser";

    private final TenantDomainService tenantDomains;
    private final RequestContextMapper contextMapper;

    /** 로그인 없이 현재 요청의 기관·사업장 범위를 확인한다. */
    public TenantScope scope() {
        return tenantDomains.requireCurrentScope();
    }

    /** 로그인한 사용자의 범위와 감사정보를 현재 요청에서 확인한다. */
    public RequestContext current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("요청 컨텍스트를 확인할 HTTP 요청이 없습니다.");
        }
        HttpServletRequest request = attributes.getRequest();
        TenantScope scope = scope();
        HttpSession session = request.getSession(false);
        Object storedUserId = session == null ? null : session.getAttribute("userId");
        if (!(storedUserId instanceof String userId) || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        if (!scope.equals(session.getAttribute(TenantRequestFilter.SESSION_SCOPE))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "현재 사업장에 접근할 수 없습니다.");
        }
        ContextUser user;
        if (request.getAttribute(CONTEXT_USER_ATTRIBUTE) instanceof ContextUserCache cached
                && cached.scope().equals(scope) && cached.userId().equals(userId)) {
            user = cached.user();
        } else {
            user = contextMapper.selectContextUser(scope, userId);
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "사용자 정보를 찾을 수 없습니다.");
            }
            request.setAttribute(CONTEXT_USER_ATTRIBUTE, new ContextUserCache(scope, userId, user));
        }
        return new RequestContext(scope, user.userId(), request.getRemoteAddr(), user.employeeNo());
    }

    private record ContextUserCache(TenantScope scope, String userId, ContextUser user) {}
}
