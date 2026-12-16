package com.wishmas.users;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Extended profiles. A user can only ever write their own; others' are read-only and filtered. */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Profiles", description = "Own profile and the limited public view of other members")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class ProfileController {

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/me/profile")
    @Operation(summary = "View my full profile")
    public ProfileResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return profiles.getMine(CurrentUser.id(jwt));
    }

    @PutMapping("/me/profile")
    @Operation(summary = "Update my profile (e-mail is not editable here)")
    public ProfileResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateFullProfileRequest request) {
        return profiles.updateMine(CurrentUser.id(jwt), request);
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "View another user's public profile (only people sharing an organization with them)")
    public PublicProfileResponse publicProfile(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId) {
        return profiles.getPublic(CurrentUser.id(jwt), userId);
    }

    @GetMapping("/{userId}/avatar")
    @Operation(summary = "Download another user's picture (same visibility rule as the public profile)")
    public ResponseEntity<byte[]> avatar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId) {
        UserAvatar avatar = profiles.getAvatarFor(CurrentUser.id(jwt), userId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(avatar.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ZERO).cachePrivate().mustRevalidate())
                .eTag("\"" + avatar.getUpdatedAt().toEpochMilli() + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(avatar.getData());
    }
}
