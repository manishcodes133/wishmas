package com.wishmas.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // @NotBlank reports missing values
        }
        String message = violation(value);
        if (message == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }

    static String violation(String value) {
        if (value.codePointCount(0, value.length()) < MIN_LENGTH) {
            return "Password must be at least " + MIN_LENGTH + " characters";
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "Password is too long (maximum " + MAX_BYTES + " bytes)";
        }
        if (value.isBlank()) {
            return "Password must not be only whitespace";
        }
        if (CommonPasswords.isCommon(value)) {
            return "This password is too common; choose something less guessable";
        }
        return null;
    }
}
