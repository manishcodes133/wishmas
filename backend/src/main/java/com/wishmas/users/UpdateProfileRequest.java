package com.wishmas.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Replaces the user's name fields. A blank {@code displayName} clears it. */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters")
                String fullName,
        @Size(max = 50) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters")
                String displayName) {}
