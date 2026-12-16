package com.wishmas.participants;

public record ParticipantRow(EventParticipant participant, String displayName, String fullName) {

    public String name() {
        return displayName != null && !displayName.isBlank() ? displayName : fullName;
    }
}
