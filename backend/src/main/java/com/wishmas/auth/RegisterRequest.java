package com.wishmas.auth;

import com.wishmas.common.validation.PasswordConfirmation;
import com.wishmas.common.validation.PasswordsMatch;
import com.wishmas.common.validation.StrongPassword;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@PasswordsMatch
public record RegisterRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters")
                String fullName,
        @NotBlank @Size(max = 254) @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "must be a valid email address")
                String email,
        @NotBlank @StrongPassword String password,
        @NotBlank String confirmPassword,
        @NotNull @AssertTrue(message = "You must accept the terms to create an account") Boolean acceptTerms)
        implements PasswordConfirmation {

    /** Never print credentials, even by accident. */
    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
