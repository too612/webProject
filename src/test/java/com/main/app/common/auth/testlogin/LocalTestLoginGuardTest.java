package com.main.app.common.auth.testlogin;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalTestLoginGuardTest {
    private MockEnvironment localEnvironment() {
        var env = new MockEnvironment();
        env.setActiveProfiles("dev");
        env.setProperty("app.test-login.enabled", "true");
        env.setProperty("server.address", "127.0.0.1");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/testdb");
        return env;
    }

    @Test
    void requiresExplicitLocalConfiguration() {
        var env = localEnvironment();
        assertThat(new LocalTestLoginGuard(env).isEnabled()).isTrue();
        env.setActiveProfiles("prod");
        assertThatThrownBy(() -> new LocalTestLoginGuard(env)).isInstanceOf(IllegalStateException.class);
        env.setActiveProfiles("dev");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://db.example.test:5432/testdb");
        assertThatThrownBy(() -> new LocalTestLoginGuard(env)).isInstanceOf(IllegalStateException.class);
        env.setProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/testdb");
        env.setProperty("server.address", "0.0.0.0");
        assertThatThrownBy(() -> new LocalTestLoginGuard(env)).isInstanceOf(IllegalStateException.class);
        assertThat(new LocalTestLoginGuard(new MockEnvironment()).isEnabled()).isFalse();
    }

    @Test
    void rejectsRemoteHostsAndCrossOriginRequests() {
        var guard = new LocalTestLoginGuard(localEnvironment());
        var request = new MockHttpServletRequest();
        request.setServerName("localhost");
        request.setRemoteAddr("127.0.0.1");
        request.setLocalAddr("127.0.0.1");
        request.addHeader("Origin", "http://localhost:5173");
        assertThat(guard.permits(request)).isTrue();
        request.setServerName("evil.example");
        assertThat(guard.permits(request)).isFalse();
        request.setServerName("localhost");
        request.setRemoteAddr("192.0.2.1");
        assertThat(guard.permits(request)).isFalse();

        var crossOrigin = new MockHttpServletRequest();
        crossOrigin.setServerName("localhost");
        crossOrigin.setRemoteAddr("127.0.0.1");
        crossOrigin.setLocalAddr("127.0.0.1");
        crossOrigin.addHeader("Origin", "https://evil.example");
        assertThat(guard.permits(crossOrigin)).isFalse();
    }
}
