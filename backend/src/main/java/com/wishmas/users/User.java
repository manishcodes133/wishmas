package com.wishmas.users;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A Wishmas account. Authentication is independent of organization membership: one account can
 * take part in many organizations, groups and events. Never serialize this entity; map it to a DTO.
 */
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(name = "email", nullable = false, updatable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "display_name")
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform_role", nullable = false)
    private PlatformRole platformRole = PlatformRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "terms_accepted_at", nullable = false)
    private Instant termsAcceptedAt;

    @Column(name = "terms_version", nullable = false)
    private String termsVersion;

    @Column(name = "time_zone", nullable = false)
    private String timeZone = "UTC";

    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    @Column(name = "reminder_emails", nullable = false)
    private boolean reminderEmails = true;

    protected User() {}

    public User(String email, String passwordHash, String fullName, Instant termsAcceptedAt, String termsVersion) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.termsAcceptedAt = termsAcceptedAt;
        this.termsVersion = termsVersion;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public PlatformRole getPlatformRole() {
        return platformRole;
    }

    public UserStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public void markEmailVerified(Instant at) {
        if (emailVerifiedAt == null) {
            emailVerifiedAt = at;
        }
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public Instant getTermsAcceptedAt() {
        return termsAcceptedAt;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public boolean isEmailNotifications() {
        return emailNotifications;
    }

    public boolean isReminderEmails() {
        return reminderEmails;
    }

    public void updatePreferences(String timeZone, boolean emailNotifications, boolean reminderEmails) {
        this.timeZone = timeZone;
        this.emailNotifications = emailNotifications;
        this.reminderEmails = reminderEmails;
    }

    /** Deliberately excludes the password hash and e-mail so accidental logging leaks nothing. */
    @Override
    public String toString() {
        return "User[id=" + getId() + "]";
    }
}
