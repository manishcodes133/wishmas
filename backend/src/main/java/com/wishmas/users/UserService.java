package com.wishmas.users;

import com.wishmas.common.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile, preferences and avatar operations for the signed-in user. */
@Service
public class UserService {

    private final UserRepository users;
    private final UserAvatarRepository avatars;
    private final UserProfileRepository profiles;
    private final AvatarProcessor avatarProcessor;
    private final Clock clock;

    public UserService(
            UserRepository users,
            UserAvatarRepository avatars,
            UserProfileRepository profiles,
            AvatarProcessor avatarProcessor,
            Clock clock) {
        this.users = users;
        this.avatars = avatars;
        this.profiles = profiles;
        this.avatarProcessor = avatarProcessor;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        return toProfile(load(userId));
    }

    @Transactional
    public UserProfileResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = load(userId);
        String fullName = request.fullName().trim();
        user.setFullName(fullName);
        // Keep the extended profile's first/last name in step with the account's full name.
        profiles.findById(userId).ifPresent(profile -> {
            int space = fullName.indexOf(' ');
            String last = space < 0 ? "" : fullName.substring(space + 1).trim();
            profile.setNames(space < 0 ? fullName : fullName.substring(0, space), last.isEmpty() ? null : last);
        });
        String display = request.displayName() == null ? "" : request.displayName().trim();
        user.setDisplayName(display.isEmpty() ? null : display);
        return toProfile(user);
    }

    @Transactional
    public UserProfileResponse updatePreferences(UUID userId, UpdatePreferencesRequest request) {
        User user = load(userId);
        user.updatePreferences(request.timeZone(), request.emailNotifications(), request.reminderEmails());
        return toProfile(user);
    }

    @Transactional
    public UserProfileResponse replaceAvatar(UUID userId, byte[] upload) {
        User user = load(userId);
        AvatarProcessor.Processed processed = avatarProcessor.process(upload);
        Instant now = Instant.now(clock);
        avatars.findById(userId).ifPresentOrElse(
                existing -> existing.replace(processed.contentType(), processed.data(), now),
                () -> avatars.save(new UserAvatar(userId, processed.contentType(), processed.data(), now)));
        avatars.flush();
        return toProfile(user);
    }

    @Transactional
    public UserProfileResponse deleteAvatar(UUID userId) {
        User user = load(userId);
        avatars.deleteById(userId);
        avatars.flush();
        return toProfile(user);
    }

    @Transactional(readOnly = true)
    public Optional<UserAvatar> findAvatar(UUID userId) {
        return avatars.findById(userId);
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
    }

    private UserProfileResponse toProfile(User user) {
        return UserProfileResponse.from(user, avatars.findUpdatedAt(user.getId()).orElse(null));
    }
}
