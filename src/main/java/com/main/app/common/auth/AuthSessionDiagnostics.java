package com.main.app.common.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AuthSessionDiagnostics {
    private static final Logger log = LoggerFactory.getLogger(AuthSessionDiagnostics.class);

    private AuthSessionDiagnostics() {
    }

    public static void record(String event, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        log.info("[AuthDiagnostic] event={} method={} path={} secure={} requestedSessionIdPresent={} "
                        + "sessionIdFromCookie={} requestedSessionIdValid={} sessionPresent={} sessionUserPresent={} "
                        + "maxInactiveSeconds={} csrfHeaderPresent={}",
                event, request.getMethod(), request.getRequestURI().replaceAll(";[^/]*", "").replaceAll("[\\r\\n]", ""),
                request.isSecure(), request.getRequestedSessionId() != null,
                request.isRequestedSessionIdFromCookie(), request.isRequestedSessionIdValid(),
                session != null, session != null && session.getAttribute("userId") != null,
                session == null ? null : session.getMaxInactiveInterval(),
                request.getHeader("X-XSRF-TOKEN") != null);
    }
}
