package com.wishmas.notifications;

import com.wishmas.common.api.PageResponse;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.notifications.NotificationDtos.NotificationView;
import com.wishmas.notifications.NotificationDtos.Preferences;
import com.wishmas.notifications.NotificationDtos.PreferencesUpdate;
import com.wishmas.notifications.NotificationDtos.UnreadCount;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "In-app notifications and preferences. Real-time: STOMP /user/queue/notifications")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "My notifications, newest first")
    public PageResponse<NotificationView> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notifications.list(CurrentUser.id(jwt), unreadOnly, page, size);
    }

    @GetMapping("/unread-count")
    public UnreadCount unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return new UnreadCount(notifications.unreadCount(CurrentUser.id(jwt)));
    }

    @PostMapping("/{notificationId}/read")
    public NotificationView markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID notificationId) {
        return notifications.markRead(CurrentUser.id(jwt), notificationId);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notifications.markAllRead(CurrentUser.id(jwt));
    }

    @GetMapping("/preferences")
    public Preferences preferences(@AuthenticationPrincipal Jwt jwt) {
        return notifications.preferences(CurrentUser.id(jwt));
    }

    @PutMapping("/preferences")
    @Operation(summary = "Update channels, reminder frequency and categories (mandatory categories stay on)")
    public Preferences updatePreferences(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferencesUpdate update) {
        return notifications.updatePreferences(CurrentUser.id(jwt), update);
    }
}
