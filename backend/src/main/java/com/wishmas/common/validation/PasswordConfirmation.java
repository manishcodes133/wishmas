package com.wishmas.common.validation;

/** Implemented by request DTOs that carry a new password and its confirmation. */
public interface PasswordConfirmation {

    String password();

    String confirmPassword();
}
