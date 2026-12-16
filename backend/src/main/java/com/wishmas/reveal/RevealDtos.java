package com.wishmas.reveal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Reveal API shapes. Nothing here ever carries an assignment pair: before the reveal no response
 * names anyone's Secret Santa, and afterwards only the caller's own giver is included.
 */
public final class RevealDtos {

    private RevealDtos() {}

    /** Where the event is in the reveal flow, from the caller's point of view. */
    public enum Phase {
        /** Matching has not happened yet (or the event was cancelled). */
        NOT_READY,
        /** Matched and before the reveal; guessing may be open. */
        GUESSING,
        /** Guessing has closed; waiting for the reveal. */
        WAITING,
        REVEALED
    }

    @Schema(name = "RevealSettings")
    public record Settings(
            boolean guessingEnabled,
            int maxGuesses,
            Instant guessDeadline,
            boolean autoReveal,
            Instant revealAt,
            String revealMessage,
            PostRevealChat postRevealChat,
            boolean giftUpdatesAfterReveal,
            Integer archiveAfterDays,
            Instant updatedAt) {}

    /** Local date-times are read in the event's time zone, like the event form. */
    @Schema(name = "UpdateRevealSettings")
    public record UpdateSettings(
            @NotNull Boolean guessingEnabled,
            @NotNull @Min(1) @Max(5) Integer maxGuesses,
            LocalDateTime guessDeadline,
            @NotNull Boolean autoReveal,
            LocalDateTime revealAt,
            @Size(max = 1000) String revealMessage,
            @NotNull PostRevealChat postRevealChat,
            @NotNull Boolean giftUpdatesAfterReveal,
            @Min(1) @Max(365) Integer archiveAfterDays) {}

    public record GuessRequest(@NotNull UUID guessedUserId) {}

    /** Someone the caller may guess: every matched participant except the caller. */
    public record Candidate(UUID userId, String name, boolean hasAvatar) {}

    /** One of the caller's own guesses. {@code correct} is null until the reveal. */
    public record Guess(UUID guessedUserId, String name, boolean hasAvatar, int attemptNo, Instant createdAt, Boolean correct) {}

    public record Guessing(
            boolean enabled,
            boolean open,
            String closedReason,
            Instant closesAt,
            int maxGuesses,
            int used,
            List<Guess> myGuesses,
            List<Candidate> candidates) {}

    /** The caller's own Secret Santa, after the reveal only. */
    public record Giver(UUID userId, String name, String username, String bio, boolean hasAvatar) {}

    public record Revealed(Instant revealedAt, String trigger, String message, Giver giver, Boolean guessedRight) {}

    public record PostReveal(PostRevealChat chat, boolean giftUpdates, boolean archived, Instant archivedAt, Instant archivesAt) {}

    /** Aggregate figures only; no names, no pairs. */
    public record Summary(int participants, int giftsDelivered, int giftsExchanged, int guessers, Integer correctGuessers) {}

    /** Organizer controls. {@code revealBlockedReason} explains why a manual reveal is not possible. */
    public record OrganizerView(Settings settings, boolean canReveal, String revealBlockedReason, boolean canEdit, Summary stats) {}

    public record RevealView(
            UUID eventId,
            String eventName,
            String status,
            String timeZone,
            Phase phase,
            Instant revealAt,
            boolean autoReveal,
            boolean participant,
            boolean hasSanta,
            Guessing guessing,
            Revealed revealed,
            PostReveal postReveal,
            Summary summary,
            OrganizerView organizer) {}
}
