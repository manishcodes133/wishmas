package com.wishmas.invitations;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Marks lapsed pending invitations EXPIRED. Reads already treat them as expired; this keeps stored status honest. */
@Component
class InvitationCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(InvitationCleanupJob.class);

    private final OrganizationInvitationRepository invitations;
    private final Clock clock;

    InvitationCleanupJob(OrganizationInvitationRepository invitations, Clock clock) {
        this.invitations = invitations;
        this.clock = clock;
    }

    @Scheduled(cron = "0 10 * * * *")
    public void expireLapsed() {
        int count = invitations.expireAllPending(Instant.now(clock));
        if (count > 0) {
            log.info("Marked {} invitations as expired", count);
        }
    }
}
