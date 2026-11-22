package com.main.app.common.tenant;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.main.app.common.auth.testlogin.LocalTestLoginGuard;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class TenantDomainService {
    public static final String LOCAL_TEST_SCOPE = TenantDomainService.class.getName() + ".localScope";
    private static final Pattern HOSTNAME = Pattern.compile(
            "[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*");

    private final TenantDomainMapper mapper;
    private final LocalTestLoginGuard localTestLoginGuard;

    static final class InvalidHostnameException extends IllegalArgumentException {
        InvalidHostnameException(String message) {
            super(message);
        }
    }

    public static final class UnmappedDomainException extends RuntimeException {
        public UnmappedDomainException() {
            super("등록된 도메인이 아닙니다.");
        }
    }

    public TenantDomainService(TenantDomainMapper mapper) {
        this(mapper, null);
    }

    @Autowired
    public TenantDomainService(TenantDomainMapper mapper, LocalTestLoginGuard localTestLoginGuard) {
        this.mapper = mapper;
        this.localTestLoginGuard = localTestLoginGuard;
    }

    public Optional<TenantScope> resolve(String hostname) {
        if (hostname == null || hostname.length() > 254 || hostname.chars().anyMatch(character -> character > 127)) {
            throw new InvalidHostnameException("An ASCII hostname is required");
        }
        String normalized = hostname.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.length() > 253 || !HOSTNAME.matcher(normalized).matches()) {
            throw new InvalidHostnameException("Invalid ASCII hostname");
        }
        return Optional.ofNullable(mapper.selectActiveScopeByDomain(normalized));
    }

    public TenantScope requireScope(String hostname) {
        return resolve(hostname).orElseThrow(UnmappedDomainException::new);
    }

    public TenantScope requireRequestScope(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null && session.getAttribute(LOCAL_TEST_SCOPE) instanceof TenantScope localScope
                && localTestLoginGuard != null && localTestLoginGuard.permits(request)) {
            TenantScope activeScope = mapper.selectActiveScope(localScope);
            if (activeScope == null) {
                throw new UnmappedDomainException();
            }
            return activeScope;
        }
        return requireScope(request.getServerName());
    }

    public TenantScope requireCurrentScope() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("기관·사업장 범위를 확인할 HTTP 요청이 없습니다.");
        }
        var request = attributes.getRequest();
        if (request.getAttribute(TenantRequestFilter.REQUEST_SCOPE) instanceof TenantScope scope) {
            return scope;
        }
        TenantScope scope = requireRequestScope(request);
        request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, scope);
        return scope;
    }
}
