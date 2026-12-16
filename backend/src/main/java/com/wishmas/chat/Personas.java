package com.wishmas.chat;

import java.security.SecureRandom;
import java.util.List;

/**
 * Festive anonymous names. A fresh one is drawn for every conversation, so the same person has
 * unrelated personas in different events (no cross-event tracking).
 */
final class Personas {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final List<String> FIRST = List.of(
            "Frosty", "Jolly", "Twinkling", "Snowy", "Cozy", "Merry", "Starry", "Velvet", "Gingerbread", "Silver",
            "Golden", "Hollyberry", "Peppermint", "Midnight", "Sparkling", "Candlelit", "Evergreen", "Sugarplum",
            "Northern", "Glittering", "Woolly", "Cinnamon", "Moonlit", "Crimson");

    private static final List<String> SECOND = List.of(
            "Santa", "Reindeer", "Snowflake", "Elf", "Pine", "Lantern", "Sleigh", "Mitten", "Comet", "Owl", "Fox",
            "Robin", "Candle", "Bell", "Snowman", "Star", "Wreath", "Nutcracker", "Polar Bear", "Penguin", "Cocoa",
            "Ornament", "Holly", "Chimney");

    private Personas() {}

    static String next() {
        String first = FIRST.get(RANDOM.nextInt(FIRST.size()));
        String second = SECOND.get(RANDOM.nextInt(SECOND.size()));
        return first + " " + second;
    }
}
