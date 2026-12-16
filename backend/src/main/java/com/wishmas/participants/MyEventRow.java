package com.wishmas.participants;

import com.wishmas.events.Event;

public record MyEventRow(EventParticipant participant, Event event, String organizationName) {}
