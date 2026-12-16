package com.wishmas.memberships;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    Optional<Membership> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    Optional<Membership> findByIdAndOrganizationId(UUID id, UUID organizationId);

    long countByOrganizationIdAndStatus(UUID organizationId, MembershipStatus status);

    long countByUserIdAndRoleAndStatus(UUID userId, MembershipRole role, MembershipStatus status);

    Optional<Membership> findByOrganizationIdAndRole(UUID organizationId, MembershipRole role);

    /**
     * Members of one organization with display data, in one query. Entities are referenced by name
     * so this module does not depend on the users module's classes.
     */
    @Query(
            value =
                    """
                    select new com.wishmas.memberships.MemberRow(
                        m.id, m.userId, m.role, m.status, m.joinedAt, u.displayName, u.fullName,
                        (select count(a) > 0 from UserAvatar a where a.userId = u.id))
                    from Membership m, User u
                    where m.organizationId = :organizationId
                      and u.id = m.userId
                      and m.status in :statuses
                    order by case m.role when 'OWNER' then 0 when 'ADMIN' then 1 else 2 end,
                             lower(coalesce(u.displayName, u.fullName)), m.id
                    """,
            countQuery =
                    "select count(m) from Membership m where m.organizationId = :organizationId and m.status in :statuses")
    Page<MemberRow> findMemberRows(
            @Param("organizationId") UUID organizationId,
            @Param("statuses") Collection<MembershipStatus> statuses,
            Pageable pageable);

    /** The caller's active organizations with role and member count: one query, no N+1. */
    @Query(
            """
            select new com.wishmas.memberships.OrganizationRow(
                o.id, o.name, o.slug, cast(o.type as string), o.logoUrl, cast(o.status as string), o.createdAt,
                m.role, m.status, m.joinedAt,
                (select count(x) from Membership x where x.organizationId = o.id and x.status = 'ACTIVE'))
            from Membership m, Organization o
            where m.userId = :userId and m.status = 'ACTIVE' and o.id = m.organizationId
            order by lower(o.name), o.id
            """)
    List<OrganizationRow> findActiveOrganizationRows(@Param("userId") UUID userId);

    /** True when both users are ACTIVE members of at least one common organization. */
    @Query(
            """
            select count(a) > 0 from Membership a, Membership b
            where a.userId = :first and b.userId = :second
              and a.organizationId = b.organizationId
              and a.status = 'ACTIVE' and b.status = 'ACTIVE'
            """)
    boolean shareActiveOrganization(@Param("first") UUID first, @Param("second") UUID second);
}
