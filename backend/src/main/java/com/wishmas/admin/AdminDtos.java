package com.wishmas.admin;

import com.wishmas.users.PlatformRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Platform administration shapes. Aggregates and account metadata only: no private content. */
public final class AdminDtos {

    private AdminDtos() {}

    public record Overview(
            long organizations,
            long suspendedOrganizations,
            long users,
            long suspendedUsers,
            long staff,
            long events,
            long activeEvents,
            long openReports,
            long newUsersLast7Days,
            long newEventsLast7Days,
            long failedEmailsLast24Hours,
            PlatformRole viewerRole) {}

    public record UserRow(
            UUID id,
            String email,
            String name,
            PlatformRole role,
            String status,
            boolean emailVerified,
            Instant createdAt,
            int organizations,
            Instant suspendedAt,
            String suspensionReason) {}

    public record OrganizationRow(
            UUID id,
            String name,
            String slug,
            String type,
            String status,
            String ownerName,
            int members,
            int events,
            Instant createdAt,
            Instant suspendedAt,
            String suspensionReason) {}

    public record EventRow(
            UUID id,
            String name,
            UUID organizationId,
            String organizationName,
            String status,
            String type,
            int participants,
            Instant createdAt,
            Instant revealScheduledAt) {}

    public record ReasonRequest(@NotBlank @Size(min = 5, max = 500) String reason) {}

    public record RoleRequest(@NotNull PlatformRole role) {}
}
