package com.wishmas.users;

import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The signed-in user's own profile. Every endpoint requires a valid access token. */
@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Users", description = "Profile, preferences and profile picture of the current user")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "View my profile")
    public UserProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.getProfile(CurrentUser.id(jwt));
    }

    @PatchMapping
    @Operation(summary = "Edit my name and preferred display name")
    public UserProfileResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return users.updateProfile(CurrentUser.id(jwt), request);
    }

    @PutMapping("/preferences")
    @Operation(summary = "Replace my account preferences")
    public UserProfileResponse updatePreferences(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdatePreferencesRequest request) {
        return users.updatePreferences(CurrentUser.id(jwt), request);
    }

    @PutMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload or replace my profile picture (PNG or JPEG, up to 2 MB)")
    public UserProfileResponse uploadAvatar(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file)
            throws IOException {
        return users.replaceAvatar(CurrentUser.id(jwt), file.getBytes());
    }

    @DeleteMapping("/avatar")
    @Operation(summary = "Remove my profile picture")
    public UserProfileResponse deleteAvatar(@AuthenticationPrincipal Jwt jwt) {
        return users.deleteAvatar(CurrentUser.id(jwt));
    }

    @GetMapping("/avatar")
    @Operation(summary = "Download my profile picture")
    public ResponseEntity<byte[]> avatar(@AuthenticationPrincipal Jwt jwt) {
        UserAvatar avatar = users.findAvatar(CurrentUser.id(jwt)).orElseThrow(() -> new ResourceNotFoundException("Avatar"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(avatar.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ZERO).cachePrivate().mustRevalidate())
                .eTag("\"" + avatar.getUpdatedAt().toEpochMilli() + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(avatar.getData());
    }
}
