package com.main.app.mypage.user.notifications;

import com.main.app.common.dto.ApiResponse;
import com.main.app.common.auth.AuthController;
import com.main.app.common.auth.UserService;
import com.main.app.mypage.user.notifications.dto.NotificationsDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mypage/user/notifications")
@RequiredArgsConstructor
public class NotificationsController {

    private final NotificationsService notificationsService;
    private final UserService userService;

    @GetMapping
    public ApiResponse<?> getNotificationSettings(HttpServletRequest request) {
        String userId = userService.requireCurrentUser(request).userId();
        NotificationsDto settings = notificationsService.getNotificationSettings(userId);
        return ApiResponse.ok(settings);
    }

    @PutMapping
    public ApiResponse<?> updateNotificationSettings(@RequestBody MarketingRequest body, HttpServletRequest request) {
        if (body.newsletter() == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "마케팅 동의 여부가 필요합니다.");
        }
        String userId = userService.requireCurrentUser(request).userId();
        userService.updateMarketingAgreement(userId, body.newsletter(), body.marketingVersion(),
                AuthController.resolveClientIp(request), request.getHeader("User-Agent"));
        return ApiResponse.ok(notificationsService.getNotificationSettings(userId));
    }

    public record MarketingRequest(Boolean newsletter, String marketingVersion) {}
}
