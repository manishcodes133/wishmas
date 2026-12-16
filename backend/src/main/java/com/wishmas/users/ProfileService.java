package com.wishmas.users;

import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.memberships.MembershipRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The extended profile (names, username, phone, bio, language) and its privacy rules. */
@Service
public class ProfileService {

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final UserAvatarRepository avatars;
    private final MembershipRepository memberships;

    public ProfileService(
            UserRepository users, UserProfileRepository profiles, UserAvatarRepository avatars, MembershipRepository memberships) {
        this.users = users;
        this.profiles = profiles;
        this.avatars = avatars;
        this.memberships = memberships;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getMine(UUID userId) {
        User user = loadUser(userId);
        return toResponse(user, profiles.findById(userId).orElseGet(() -> defaultsFor(user)));
    }

    @Transactional
    public ProfileResponse updateMine(UUID userId, UpdateFullProfileRequest request) {
        User user = loadUser(userId);
        UserProfile profile = profiles.findById(userId).orElseGet(() -> profiles.save(new UserProfile(userId)));

        String username = blankToNull(request.username());
        username = username == null ? null : username.toLowerCase(Locale.ROOT);
        if (username != null && profiles.existsByUsernameAndUserIdNot(username, userId)) {
            throw new FieldValidationException("username", "This username is already taken");
        }

        String first = request.firstName().trim();
        String last = blankToNull(request.lastName());
        profile.setNames(first, last);
        profile.update(username, blankToNull(request.phoneNumber()), blankToNull(request.bio()), request.preferredLanguage());

        // The account keeps one "full name" for places that need a single string.
        user.setFullName(last == null ? first : first + " " + last);
        user.setDisplayName(blankToNull(request.displayName()));
        user.setTimeZone(request.timeZone());

        profiles.flush();
        users.flush();
        return toResponse(user, profile);
    }

    /**
     * Another user's profile, limited to the public fields. Visible only to people who share an ACTIVE
     * organization with them (or to the user themselves); everyone else gets 404, so the existence of
     * accounts is not revealed.
     */
    @Transactional(readOnly = true)
    public PublicProfileResponse getPublic(UUID viewerId, UUID targetId) {
        requireMayView(viewerId, targetId);
        User user = users.findById(targetId).orElseThrow(() -> new ResourceNotFoundException("Profile"));
        if (!user.isActive()) {
            throw new ResourceNotFoundException("Profile");
        }
        UserProfile profile = profiles.findById(targetId).orElse(null);
        var avatarUpdatedAt = avatars.findUpdatedAt(targetId).orElse(null);
        return new PublicProfileResponse(
                targetId,
                user.getDisplayName() != null ? user.getDisplayName() : user.getFullName(),
                profile != null ? profile.getUsername() : null,
                profile != null ? profile.getBio() : null,
                avatarUpdatedAt != null,
                avatarUpdatedAt != null ? avatarUpdatedAt.toEpochMilli() : null);
    }

    /** Another user's picture, under the same visibility rule as {@link #getPublic}. */
    @Transactional(readOnly = true)
    public UserAvatar getAvatarFor(UUID viewerId, UUID targetId) {
        requireMayView(viewerId, targetId);
        return avatars.findById(targetId).orElseThrow(() -> new ResourceNotFoundException("Avatar"));
    }

    private void requireMayView(UUID viewerId, UUID targetId) {
        if (!viewerId.equals(targetId) && !memberships.shareActiveOrganization(viewerId, targetId)) {
            throw new ResourceNotFoundException("Profile");
        }
    }

    private User loadUser(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
    }

    /** For accounts without a profile row yet: split the registered full name. */
    private UserProfile defaultsFor(User user) {
        UserProfile profile = new UserProfile(user.getId());
        String full = user.getFullName().trim();
        int space = full.indexOf(' ');
        profile.setNames(space < 0 ? full : full.substring(0, space), space < 0 ? null : blankToNull(full.substring(space + 1)));
        return profile;
    }

    private ProfileResponse toResponse(User user, UserProfile profile) {
        var avatarUpdatedAt = avatars.findUpdatedAt(user.getId()).orElse(null);
        String display = user.getDisplayName();
        return new ProfileResponse(
                user.getId(),
                profile.getFirstName(),
                profile.getLastName(),
                user.getFullName(),
                display,
                display != null ? display : user.getFullName(),
                profile.getUsername(),
                user.getEmail(),
                user.isEmailVerified(),
                profile.getPhoneNumber(),
                profile.getBio(),
                user.getTimeZone(),
                profile.getPreferredLanguage(),
                avatarUpdatedAt != null,
                avatarUpdatedAt != null ? avatarUpdatedAt.toEpochMilli() : null,
                user.getCreatedAt(),
                profile.getUpdatedAt() != null ? profile.getUpdatedAt() : user.getUpdatedAt());
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
