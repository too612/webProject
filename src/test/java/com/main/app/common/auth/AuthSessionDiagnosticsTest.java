package com.main.app.common.auth;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class AuthSessionDiagnosticsTest {
    private final Logger logger = (Logger) LoggerFactory.getLogger(AuthSessionDiagnostics.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachLogs() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachLogs() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void recordsMissingCookieWithoutCreatingSession() {
        var request = new MockHttpServletRequest("GET", "/api/auth/check");

        AuthSessionDiagnostics.record("session-check", request);

        assertThat(request.getSession(false)).isNull();
        assertThat(message()).contains("event=session-check", "requestedSessionIdPresent=false",
                "sessionPresent=false", "sessionUserPresent=false");
    }

    @Test
    void distinguishesAnExpiredCookieFromAnAuthenticatedSessionWithoutSecrets() {
        var request = new MockHttpServletRequest("GET", "/api/auth/check;jsessionid=private-url-session");
        request.setRequestedSessionId("private-cookie-session");
        request.setRequestedSessionIdFromCookie(true);
        request.setRequestedSessionIdValid(false);
        request.setCookies(new Cookie("JSESSIONID", "private-cookie-session"));
        request.setQueryString("password=private-password");
        request.addHeader("X-XSRF-TOKEN", "private-csrf");
        request.addHeader("Authorization", "Bearer private-bearer");
        request.getSession().setAttribute("userId", "private-user");
        var session = request.getSession(false);

        AuthSessionDiagnostics.record("session-check", request);

        assertThat(request.getSession(false)).isSameAs(session);
        assertThat(message()).contains("path=/api/auth/check ", "requestedSessionIdPresent=true",
                "sessionIdFromCookie=true", "requestedSessionIdValid=false",
                "sessionPresent=true", "sessionUserPresent=true", "csrfHeaderPresent=true");
        assertThat(message()).doesNotContain("private-", "password=", "Authorization");
    }

    private String message() {
        assertThat(appender.list).hasSize(1);
        return appender.list.getFirst().getFormattedMessage();
    }
}
