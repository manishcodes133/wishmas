package com.wishmas.participants;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventParticipantRepository extends JpaRepository<EventParticipant, UUID> {

    Optional<EventParticipant> findByEventIdAndUserId(UUID eventId, UUID userId);

    Optional<EventParticipant> findByIdAndEventId(UUID id, UUID eventId);

    long countByEventIdAndStatusIn(UUID eventId, Collection<ParticipantStatus> statuses);

    List<EventParticipant> findByEventIdAndStatus(UUID eventId, ParticipantStatus status);

    @Query("select p.status, count(p) from EventParticipant p where p.eventId = :eventId group by p.status")
    List<Object[]> countByStatus(@Param("eventId") UUID eventId);

    @Query("""
            select count(p) from EventParticipant p
            where p.eventId = :eventId and p.status = com.wishmas.participants.ParticipantStatus.APPROVED
              and p.onboardingCompletedAt is null
            """)
    long countOnboardingIncomplete(@Param("eventId") UUID eventId);

    /** One event's participants with their names. {@code search} is an escaped LIKE pattern, or empty. */
    @Query(
            value = """
                    select new com.wishmas.participants.ParticipantRow(p, u.displayName, u.fullName)
                    from EventParticipant p, com.wishmas.users.User u
                    where u.id = p.userId and p.eventId = :eventId and p.status in :statuses
                      and (:search = '' or lower(coalesce(u.displayName, '')) like :search escape '!'
                           or lower(u.fullName) like :search escape '!')
                    """,
            countQuery = """
                    select count(p) from EventParticipant p, com.wishmas.users.User u
                    where u.id = p.userId and p.eventId = :eventId and p.status in :statuses
                      and (:search = '' or lower(coalesce(u.displayName, '')) like :search escape '!'
                           or lower(u.fullName) like :search escape '!')
                    """)
    Page<ParticipantRow> search(
            @Param("eventId") UUID eventId,
            @Param("statuses") Collection<ParticipantStatus> statuses,
            @Param("search") String search,
            Pageable pageable);

    /** The caller's participations, in organizations they are still an active member of. Drafts never appear. */
    @Query(
            value = """
                    select new com.wishmas.participants.MyEventRow(p, e, o.name)
                    from EventParticipant p, com.wishmas.events.Event e, com.wishmas.organizations.Organization o,
                         com.wishmas.memberships.Membership m
                    where p.userId = :userId and e.id = p.eventId and o.id = e.organizationId
                      and m.organizationId = o.id and m.userId = :userId
                      and m.status = com.wishmas.memberships.MembershipStatus.ACTIVE
                      and e.status <> com.wishmas.events.EventStatus.DRAFT
                      and p.status in :statuses
                    """,
            countQuery = """
                    select count(p)
                    from EventParticipant p, com.wishmas.events.Event e, com.wishmas.memberships.Membership m
                    where p.userId = :userId and e.id = p.eventId
                      and m.organizationId = e.organizationId and m.userId = :userId
                      and m.status = com.wishmas.memberships.MembershipStatus.ACTIVE
                      and e.status <> com.wishmas.events.EventStatus.DRAFT
                      and p.status in :statuses
                    """)
    Page<MyEventRow> findMine(
            @Param("userId") UUID userId, @Param("statuses") Collection<ParticipantStatus> statuses, Pageable pageable);
}
