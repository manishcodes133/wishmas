package com.wishmas.memberships;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A user's membership of an organization. References are plain ids (not entity associations) so
 * this module has no compile-time dependency on the organizations module and listing members never
 * triggers lazy loads. Never serialize this entity; map it to a DTO.
 */
@Entity
@Table(name = "memberships")
public class Membership extends BaseEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private MembershipRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MembershipStatus status = MembershipStatus.ACTIVE;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    protected Membership() {}

    public Membership(UUID organizationId, UUID userId, MembershipRole role, Instant joinedAt) {
        this.organizationId = organizationId;
        this.userId = userId;
        this.role = role;
        this.joinedAt = joinedAt;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getUserId() {
        return userId;
    }

    public MembershipRole getRole() {
        return role;
    }

    public void setRole(MembershipRole role) {
        this.role = role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == MembershipStatus.ACTIVE;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    /** Returns a member who earlier left (status LEFT) to the organization, as if newly joined with {@code newRole}. */
    public void rejoin(MembershipRole newRole, Instant now) {
        this.role = newRole;
        this.status = MembershipStatus.ACTIVE;
        this.leftAt = null;
        this.joinedAt = now;
    }

    /** Moves to {@code next}, keeping {@code left_at} consistent with the table's CHECK constraint. */
    public void changeStatus(MembershipStatus next, Instant now) {
        this.status = next;
        this.leftAt = next == MembershipStatus.LEFT ? now : null;
    }
}
