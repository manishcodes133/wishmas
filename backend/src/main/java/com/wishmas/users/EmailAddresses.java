package com.wishmas.users;

import java.util.Locale;

/** E-mail normalisation shared by registration, login and recovery so lookups always agree. */
public final class EmailAddresses {

    private EmailAddresses() {}

    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
