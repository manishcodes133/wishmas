package com.wishmas.users;

import com.wishmas.common.validation.ValidTimeZone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Replaces the editable profile. There is deliberately no e-mail, password, role or id field: those
 * are not editable here, and any such property sent by a client is ignored. A blank optional value
 * clears it.
 */
public record UpdateFullProfileRequest(
        @NotBlank @Size(max = 50) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters") String firstName,
        @Size(max = 50) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters") String lastName,
        @Size(max = 50) @Pattern(regexp = "^[^\\p{Cntrl}<>]*$", message = "contains invalid characters") String displayName,
        @Size(max = 30)
                @Pattern(regexp = "^$|^[A-Za-z0-9][A-Za-z0-9_.-]{2,29}$", message = "use 3-30 letters, numbers, dots, dashes or underscores")
                String username,
        @Size(max = 20) @Pattern(regexp = "^$|^\\+?[0-9 ()\\-.]{7,20}$", message = "enter a valid phone number") String phoneNumber,
        @Size(max = 500)
                @Pattern(regexp = "^[^<>\\p{Cntrl}]*(?:[\\r\\n]+[^<>\\p{Cntrl}]*)*$", message = "contains invalid characters")
                String bio,
        @NotBlank @ValidTimeZone String timeZone,
        @NotBlank @Pattern(regexp = "^[a-z]{2,3}(-[A-Za-z0-9]{2,8})?$", message = "use a language code such as en or pt-BR")
                String preferredLanguage) {}
