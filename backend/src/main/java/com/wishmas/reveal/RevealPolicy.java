package com.wishmas.reveal;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * What other modules (chat, gifts) may do once an event has been revealed. Reads only the
 * organizer's post-reveal settings and whether the event is archived: no assignment data.
 */
@Component
public class RevealPolicy {

    /**
     * @param revealed  the reveal has happened
     * @param chat      what the chat does after the reveal
     * @param giftUpdates gift tracking stays editable after the reveal
     * @param archived  the post-reveal period has ended: everything is read-only
     */
    public record PostReveal(boolean revealed, PostRevealChat chat, boolean giftUpdates, boolean archived, Instant archivedAt) {

        /** Chat may still be written to after the reveal. */
        public boolean chatWritable() {
            return revealed && !archived && chat != PostRevealChat.READ_ONLY;
        }

        /** The recipient sees their Santa's real name in the chat. */
        public boolean chatIdentified() {
            return revealed && chat == PostRevealChat.IDENTIFIED;
        }

        public boolean giftsWritable() {
            return revealed && !archived && giftUpdates;
        }
    }

    private final RevealStore store;

    RevealPolicy(RevealStore store) {
        this.store = store;
    }

    public PostReveal postReveal(UUID eventId) {
        RevealStore.SettingsRow s = store.settings(eventId);
        return store.reveal(eventId)
                .map(r -> new PostReveal(true, s.postRevealChat(), s.giftUpdatesAfterReveal(), r.archivedAt() != null, r.archivedAt()))
                .orElse(new PostReveal(false, s.postRevealChat(), s.giftUpdatesAfterReveal(), false, null));
    }
}
