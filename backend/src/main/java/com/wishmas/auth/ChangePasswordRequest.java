package com.wishmas.auth;

import com.wishmas.common.validation.PasswordConfirmation;
import com.wishmas.common.validation.PasswordsMatch;
import com.wishmas.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code password} is the NEW password (same field name as registration and reset). */
@PasswordsMatch
public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String currentPassword,
        @NotBlank @StrongPassword String password,
        @NotBlank String confirmPassword)
        implements PasswordConfirmation {

    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
