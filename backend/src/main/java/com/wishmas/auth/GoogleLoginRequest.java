package com.wishmas.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The Google ID token ("credential") the browser received from Google Identity Services. */
public record GoogleLoginRequest(@NotBlank @Size(max = 4096) String credential) {

    @Override
    public String toString() {
        return "GoogleLoginRequest[redacted]";
    }
}
