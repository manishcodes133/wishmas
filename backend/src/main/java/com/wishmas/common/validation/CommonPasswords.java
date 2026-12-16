package com.wishmas.common.validation;

import java.util.Locale;
import java.util.Set;

/**
 * Small deny-list of the most common passwords. It is a floor, not a complete breach corpus: the
 * length requirement does most of the work (NIST SP 800-63B: no composition rules, block known
 * weak values). Replace with a larger list or a breached-password service when one is available.
 */
public final class CommonPasswords {

    private static final Set<String> COMMON = Set.of(
            "password", "password1", "password12", "password123", "password1234", "passw0rd123",
            "1234567890", "12345678910", "123456789012", "0123456789", "1111111111", "0000000000",
            "qwertyuiop", "qwerty1234", "qwerty12345", "qwertyuiop1", "asdfghjkl1", "asdfghjklq",
            "iloveyou12", "iloveyou123", "welcome123", "welcome1234", "letmein123", "letmein1234",
            "admin12345", "administrator", "changeme123", "changeme12", "trustno1234", "monkey1234",
            "dragon1234", "football123", "baseball123", "superman123", "abc1234567", "abcdefghij",
            "abcd123456", "1q2w3e4r5t", "1qaz2wsx3e", "zxcvbnm123", "passwordpassword", "christmas123",
            "christmas2026", "wishmas123", "wishmas1234", "santaclaus", "secretsanta", "merrychristmas");

    private CommonPasswords() {}

    public static boolean isCommon(String password) {
        return password != null && COMMON.contains(password.toLowerCase(Locale.ROOT));
    }
}
