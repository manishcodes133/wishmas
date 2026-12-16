package com.wishmas.auth;

import com.wishmas.config.AuthProperties;
import jakarta.annotation.PreDestroy;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends security e-mails only after the transaction that created the token committed (so a link
 * never points at a rolled-back token) and off the request thread (so response time does not reveal
 * whether an address exists). Failures are logged without the token or address and never fail the
 * request.
 */
@Component
class AuthEmailListener {

    private static final Logger log = LoggerFactory.getLogger(AuthEmailListener.class);

    private final AuthMailer mailer;
    private final String frontendBaseUrl;
    private final ExecutorService executor;

    AuthEmailListener(AuthMailer mailer, AuthProperties properties) {
        this.mailer = mailer;
        this.frontendBaseUrl = properties.frontendBaseUrl().replaceAll("/+$", "");
        this.executor = properties.mailAsync() ? Executors.newVirtualThreadPerTaskExecutor() : null;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void on(AuthEmailEvent event) {
        if (executor == null) {
            deliver(event);
        } else {
            executor.execute(() -> deliver(event));
        }
    }

    private void deliver(AuthEmailEvent event) {
        try {
            String token = URLEncoder.encode(event.rawToken(), StandardCharsets.UTF_8);
            switch (event.kind()) {
                case VERIFY_EMAIL -> mailer.sendVerificationEmail(
                        event.toEmail(), event.toName(), frontendBaseUrl + "/verify-email?token=" + token);
                case RESET_PASSWORD -> mailer.sendPasswordResetEmail(
                        event.toEmail(), event.toName(), frontendBaseUrl + "/reset-password?token=" + token);
            }
        } catch (RuntimeException ex) {
            log.error("Could not send {} email ({})", event.kind(), ex.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void shutdown() {
        if (executor != null) {
            executor.shutdown();
        }
    }
}
