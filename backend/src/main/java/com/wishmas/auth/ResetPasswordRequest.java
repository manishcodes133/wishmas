package com.wishmas.auth;

import com.wishmas.common.validation.PasswordConfirmation;
import com.wishmas.common.validation.PasswordsMatch;
import com.wishmas.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@PasswordsMatch
public record ResetPasswordRequest(
        @NotBlank @Size(max = 128) String token,
        @NotBlank @StrongPassword String password,
        @NotBlank String confirmPassword)
        implements PasswordConfirmation {

    @Override
    public String toString() {
        return "ResetPasswordRequest[redacted]";
    }
}
