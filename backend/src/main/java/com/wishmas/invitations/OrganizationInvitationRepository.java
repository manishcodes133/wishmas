package com.wishmas.invitations;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface OrganizationInvitationRepository extends JpaRepository<OrganizationInvitation, UUID> {

    Optional<OrganizationInvitation> findByTokenHash(String tokenHash);

    boolean existsByOrganizationIdAndInvitedEmailAndStatus(UUID organizationId, String invitedEmail, InvitationStatus status);

    long countByOrganizationIdAndStatus(UUID organizationId, InvitationStatus status);

    /** Row lock: concurrent accepts/declines/revokes of one invitation run one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from OrganizationInvitation i where i.tokenHash = :hash")
    Optional<OrganizationInvitation> lockByTokenHash(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from OrganizationInvitation i where i.id = :id and i.organizationId = :organizationId")
    Optional<OrganizationInvitation> lockByIdAndOrganizationId(
            @Param("id") UUID id, @Param("organizationId") UUID organizationId);

    /**
     * One organization's invitations. {@code status} is ALL, or a status where PENDING means "not yet
     * expired" and EXPIRED includes pending rows past their expiry. {@code search} is a LIKE pattern
     * (already escaped) or an empty string.
     */
    @Query(
            """
            select i from OrganizationInvitation i
            where i.organizationId = :organizationId
              and (:search = '' or i.invitedEmail like :search escape '!')
              and (:status = 'ALL'
                   or (:status = 'PENDING' and i.status = 'PENDING' and i.expiresAt > :now)
                   or (:status = 'EXPIRED' and (i.status = 'EXPIRED' or (i.status = 'PENDING' and i.expiresAt <= :now)))
                   or (:status in ('ACCEPTED', 'DECLINED', 'REVOKED') and cast(i.status as string) = :status))
            """)
    Page<OrganizationInvitation> search(
            @Param("organizationId") UUID organizationId,
            @Param("status") String status,
            @Param("search") String search,
            @Param("now") Instant now,
            Pageable pageable);

    /** Turns lapsed PENDING invitations for these addresses into EXPIRED, freeing the one-pending slot. */
    @Modifying
    @Transactional
    @Query(
            """
            update OrganizationInvitation i set i.status = com.wishmas.invitations.InvitationStatus.EXPIRED, i.version = i.version + 1
            where i.organizationId = :organizationId and i.invitedEmail in :emails
              and i.status = com.wishmas.invitations.InvitationStatus.PENDING and i.expiresAt <= :now
            """)
    int expirePending(
            @Param("organizationId") UUID organizationId, @Param("emails") Collection<String> emails, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query(
            """
            update OrganizationInvitation i set i.status = com.wishmas.invitations.InvitationStatus.EXPIRED, i.version = i.version + 1
            where i.status = com.wishmas.invitations.InvitationStatus.PENDING and i.expiresAt <= :now
            """)
    int expireAllPending(@Param("now") Instant now);

    /** Records the outcome of the mail attempt for the invitation's current token (not for a revoked or accepted one). */
    @Modifying
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query(
            """
            update OrganizationInvitation i set i.deliveryStatus = :delivery, i.version = i.version + 1
            where i.id = :id and i.status = com.wishmas.invitations.InvitationStatus.PENDING
              and i.deliveryStatus = com.wishmas.invitations.DeliveryStatus.QUEUED and i.sendCount = :sendCount
            """)
    int updateDelivery(@Param("id") UUID id, @Param("sendCount") int sendCount, @Param("delivery") DeliveryStatus delivery);
}
