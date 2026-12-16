package com.wishmas.organizations;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/** Builds URL-safe slugs: lower-case ASCII letters and digits separated by single hyphens. */
public final class Slugs {

    private static final int MAX_BASE = 48;
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Slugs() {}

    static String base(String name) {
        return base(name, "group");
    }

    static String base(String name, String fallback) {
        String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > MAX_BASE) {
            slug = slug.substring(0, MAX_BASE).replaceAll("-+$", "");
        }
        // Names made only of symbols or non-Latin letters have no usable ASCII; fall back.
        return slug.length() >= 3 ? slug : (slug.isEmpty() ? fallback : slug + "-" + fallback);
    }

    /** The plain slug when free, otherwise the slug plus a short random suffix until one is free. */
    static String unique(String name, Predicate<String> taken) {
        return unique(name, "group", taken);
    }

    /** Like {@link #unique(String, Predicate)}; {@code fallback} is used when the name has no usable ASCII. */
    public static String unique(String name, String fallback, Predicate<String> taken) {
        String base = base(name, fallback);
        if (!taken.test(base)) {
            return base;
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = base + "-" + randomSuffix(attempt < 10 ? 4 : 8);
            if (!taken.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique slug");
    }

    private static String randomSuffix(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
