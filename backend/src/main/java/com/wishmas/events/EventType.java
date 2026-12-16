package com.wishmas.events;

/** Kind of event. SECRET_SANTA is the primary one; new kinds can be added (and the DB CHECK extended) later. */
public enum EventType {
    SECRET_SANTA,
    GIFT_EXCHANGE,
    CHRISTMAS_CELEBRATION,
    CUSTOM
}
