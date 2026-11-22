package com.main.app.common.auth.testlogin;

import java.util.List;
import java.util.Map;

import com.main.app.common.auth.PermissionService;
import com.main.app.common.auth.UserMapper;
import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.dto.ApiResponse;
import com.main.app.common.tenant.TenantDomainMapper;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth/test-login")
@Profile("dev & !prod")
@ConditionalOnProperty(name = "app.test-login.enabled", havingValue = "true")
public class TestLoginController {
    private static final int PAGE_SIZE = 30;
    private final LocalTestLoginGuard guard;
    private final TestLoginMapper mapper;
    private final TenantDomainMapper domains;
    private final TenantDomainService tenantDomains;
    private final UserMapper users;
    private final PermissionService permissions;

    public TestLoginController(LocalTestLoginGuard guard, TestLoginMapper mapper, TenantDomainMapper domains,
            TenantDomainService tenantDomains, UserMapper users, PermissionService permissions) {
        this.guard = guard;
        this.mapper = mapper;
        this.domains = domains;
        this.tenantDomains = tenantDomains;
        this.users = users;
        this.permissions = permissions;
    }

    record Page<T>(List<T> items, long totalCount, int page, int pageSize, boolean hasMore) {}
    record ScopeRequest(String tenantId, String branchId) {}
    record LoginRequest(String userId) {}

    @GetMapping("/corps")
    public ApiResponse<Page<TestLoginMapper.Corp>> corps(HttpServletRequest request,
            @RequestParam(defaultValue = "") String name, @RequestParam(defaultValue = "") String domain,
            @RequestParam(defaultValue = "0") int page) {
        guard.requireAllowed(request);
        String searchedName = term(name);
        String searchedDomain = term(domain);
        validatePage(page);
        long count = mapper.countCorps(searchedName, searchedDomain);
        int currentPage = currentPage(page, count);
        return ApiResponse.ok(page(mapper.selectCorps(searchedName, searchedDomain, offset(currentPage)), count, currentPage));
    }

    @PostMapping("/scope")
    public ApiResponse<Void> selectScope(HttpServletRequest request, @RequestBody ScopeRequest body) {
        guard.requireAllowed(request);
        TenantScope scope;
        try {
            scope = new TenantScope(Long.parseLong(body.tenantId()), Long.parseLong(body.branchId()));
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기관·사업장 식별자가 올바르지 않습니다.");
        }
        if (domains.selectActiveScope(scope) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "활성 사업장을 찾을 수 없습니다.");
        }
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(TenantDomainService.LOCAL_TEST_SCOPE, scope);
        session.setAttribute(TenantRequestFilter.SESSION_SCOPE, scope);
        return ApiResponse.ok(null);
    }

    @GetMapping("/users")
    public ApiResponse<Page<TestLoginMapper.User>> users(HttpServletRequest request,
            @RequestParam(defaultValue = "") String name, @RequestParam(defaultValue = "") String department,
            @RequestParam(defaultValue = "0") int page) {
        guard.requireAllowed(request);
        TenantScope scope = selectedScope(request);
        String searchedName = term(name);
        String searchedDepartment = term(department);
        validatePage(page);
        long count = mapper.countUsers(scope, searchedName, searchedDepartment);
        int currentPage = currentPage(page, count);
        return ApiResponse.ok(page(mapper.selectUsers(scope, searchedName, searchedDepartment, offset(currentPage)), count, currentPage));
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(HttpServletRequest request, @RequestBody LoginRequest body) {
        guard.requireAllowed(request);
        TenantScope scope = selectedScope(request);
        if (body.userId() == null || body.userId().isBlank() || body.userId().length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "사용자를 선택해 주세요.");
        }
        UserDto user = users.selectUserByUserId(scope, body.userId());
        if (user == null || !user.isAccountUsable()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "사용할 수 없는 계정입니다.");
        }
        var roles = permissions.getUserRoleIds(scope, user.getUserId());
        var effectivePermissions = permissions.getEffectivePermissions(user.getUserId()).get("permissions");
        if (effectivePermissions == null) {
            throw new IllegalStateException("사용자 권한을 확인할 수 없습니다.");
        }
        HttpSession session = request.getSession(false);
        request.changeSessionId();
        user.setPassword(null);
        session.setAttribute("userId", user.getUserId());
        session.setAttribute("userName", user.getUserName());
        session.setAttribute("loginUser", user);
        session.removeAttribute("auth.validatedAt");
        session.removeAttribute("auth.roles");
        return ApiResponse.ok(Map.of(
                "userId", user.getUserId(),
                "username", user.getUserName(),
                "roles", roles,
                "permissions", effectivePermissions,
                "serviceAccess", user.serviceAccess()));
    }

    private TenantScope selectedScope(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(TenantDomainService.LOCAL_TEST_SCOPE) instanceof TenantScope)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "먼저 사업장을 선택해 주세요.");
        }
        return tenantDomains.requireRequestScope(request);
    }

    private static void validatePage(int page) {
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지 번호가 올바르지 않습니다.");
        }
    }

    private static long offset(int page) {
        return (long) page * PAGE_SIZE;
    }

    private static int currentPage(int requestedPage, long count) {
        return (int) Math.min(requestedPage, Math.max(0, (count - 1) / PAGE_SIZE));
    }

    private static String term(String value) {
        if (value.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어가 너무 깁니다.");
        }
        return value.trim();
    }

    private static <T> Page<T> page(List<T> rows, long count, int currentPage) {
        return new Page<>(rows, count, currentPage, PAGE_SIZE, offset(currentPage) + PAGE_SIZE < count);
    }
}
