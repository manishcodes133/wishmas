package com.wishmas.cards;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Greeting card API shapes. Anonymous cards never carry the sender in what the recipient receives. */
public final class CardDtos {

    private CardDtos() {}

    static final String MULTILINE = "^(?:[^\\p{Cc}]|[\\n\\r\\t])*$";

    public enum Status { SCHEDULED, DELIVERED, CANCELLED }

    public record Person(UUID userId, String displayName, boolean hasAvatar) {}

    public record Template(String key, String label) {}

    public record CardSettings(boolean enabled, boolean allowAnonymous, boolean canSend, String readOnlyReason, List<Template> templates) {}

    public record SendCard(
            @NotNull UUID recipientUserId,
            @NotBlank @Pattern(regexp = "^[A-Z_]{2,40}$") String template,
            @NotBlank @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String message,
            Boolean anonymous,
            @Schema(description = "Deliver later (at least 5 minutes and at most 60 days ahead); null sends now") Instant deliverAt) {}

    public record ReceivedCard(
            UUID id,
            String template,
            String message,
            boolean anonymous,
            @Schema(description = "Null for anonymous cards") Person from,
            Instant deliveredAt,
            boolean read) {}

    public record SentCard(UUID id, Person to, String template, String message, boolean anonymous, Status status, Instant deliverAt, Instant deliveredAt,
            Instant createdAt) {}
}
