package com.main.app.common.auth.testlogin;

import java.util.Arrays;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class LocalTestLoginGuard {
    private static final Pattern LOCAL_DATABASE = Pattern.compile(
            "^jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]+)?/[^/?#]+(?:\\?.*)?$",
            Pattern.CASE_INSENSITIVE);
    private final boolean enabled;

    public LocalTestLoginGuard(Environment environment) {
        enabled = environment.getProperty("app.test-login.enabled", Boolean.class, false);
        if (enabled && (!environment.acceptsProfiles(Profiles.of("dev & !prod"))
                || !Arrays.equals(environment.getActiveProfiles(), new String[] { "dev" })
                || !"127.0.0.1".equals(environment.getProperty("server.address"))
                || !LOCAL_DATABASE.matcher(environment.getProperty("spring.datasource.url", "")).matches())) {
            throw new IllegalStateException("Local test login requires only the dev profile, a loopback server and a local PostgreSQL URL.");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean permits(HttpServletRequest request) {
        if (!enabled || !"localhost".equalsIgnoreCase(request.getServerName())
                || !isLoopback(request.getRemoteAddr()) || !isLoopback(request.getLocalAddr())) {
            return false;
        }
        String origin = request.getHeader("Origin");
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        return (origin == null || "http://localhost:5173".equals(origin))
                && !"cross-site".equalsIgnoreCase(fetchSite);
    }

    public void requireAllowed(HttpServletRequest request) {
        if (!permits(request)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private boolean isLoopback(String address) {
        return "127.0.0.1".equals(address) || "::1".equals(address)
                || "0:0:0:0:0:0:0:1".equals(address);
    }
}
