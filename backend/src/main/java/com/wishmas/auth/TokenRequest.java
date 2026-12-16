package com.wishmas.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Carries a single e-mailed token (verification or reset validation). */
public record TokenRequest(@NotBlank @Size(max = 128) String token) {

    @Override
    public String toString() {
        return "TokenRequest[redacted]";
    }
}
