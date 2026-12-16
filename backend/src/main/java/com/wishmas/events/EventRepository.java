package com.wishmas.events;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, UUID> {

    boolean existsByOrganizationIdAndSlug(UUID organizationId, String slug);

    /** Row lock for lifecycle actions, so two organizers (or an organizer and the scheduler) cannot race. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> lockById(@Param("id") UUID id);

    /**
     * One organization's events. {@code status}/{@code type} are ALL or a value; {@code search} is an
     * escaped LIKE pattern on the lower-cased name, or empty. Drafts are only included for organizers.
     */
    @Query(
            """
            select e from Event e
            where e.organizationId = :organizationId
              and (:includeDrafts = true or e.status <> com.wishmas.events.EventStatus.DRAFT)
              and (:status = 'ALL' or cast(e.status as string) = :status)
              and (:type = 'ALL' or cast(e.type as string) = :type)
              and (:search = '' or lower(e.name) like :search escape '!')
            """)
    Page<Event> search(
            @Param("organizationId") UUID organizationId,
            @Param("includeDrafts") boolean includeDrafts,
            @Param("status") String status,
            @Param("type") String type,
            @Param("search") String search,
            Pageable pageable);
}
