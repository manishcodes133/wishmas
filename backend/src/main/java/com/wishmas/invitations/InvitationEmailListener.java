package com.wishmas.invitations;

import com.wishmas.config.AuthProperties;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends an invitation e-mail only after the transaction that stored the invitation committed (so a
 * link never points at a rolled-back invitation), off the request thread, exactly once per event,
 * and records the outcome on the invitation (SENT / FAILED) so a failure is visible and fixable by
 * "resend". Logs name the invitation id and the failure type only: never the token, link or address.
 */
@Component
class InvitationEmailListener {

    private static final Logger log = LoggerFactory.getLogger(InvitationEmailListener.class);

    private final InvitationMailer mailer;
    private final OrganizationInvitationRepository invitations;
    private final ExecutorService executor;

    InvitationEmailListener(InvitationMailer mailer, OrganizationInvitationRepository invitations, AuthProperties properties) {
        this.mailer = mailer;
        this.invitations = invitations;
        this.executor = properties.mailAsync() ? Executors.newVirtualThreadPerTaskExecutor() : null;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void on(InvitationMessage message) {
        if (executor == null) {
            deliver(message);
        } else {
            executor.execute(() -> deliver(message));
        }
    }

    private void deliver(InvitationMessage message) {
        DeliveryStatus outcome;
        try {
            mailer.send(message);
            outcome = DeliveryStatus.SENT;
            log.info("Invitation {} e-mail sent", message.invitationId());
        } catch (RuntimeException ex) {
            outcome = DeliveryStatus.FAILED;
            // Safe preview for local development: enough to see what happened, never the link.
            log.warn(
                    "Invitation {} e-mail could NOT be delivered ({}). The invitation exists; resend it, or copy a link, from the invitations page.",
                    message.invitationId(),
                    ex.getClass().getSimpleName());
        }
        try {
            invitations.updateDelivery(message.invitationId(), message.sendCount(), outcome);
        } catch (RuntimeException ex) {
            log.error("Could not record delivery status of invitation {} ({})", message.invitationId(), ex.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void shutdown() {
        if (executor != null) {
            executor.shutdown();
        }
    }
}
