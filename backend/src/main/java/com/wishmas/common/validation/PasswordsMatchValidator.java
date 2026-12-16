package com.wishmas.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, PasswordConfirmation> {

    @Override
    public boolean isValid(PasswordConfirmation value, ConstraintValidatorContext context) {
        if (value == null || value.password() == null || value.confirmPassword() == null) {
            return true; // missing values are reported by their own constraints
        }
        boolean matches = MessageDigest.isEqual(
                value.password().getBytes(StandardCharsets.UTF_8),
                value.confirmPassword().getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("confirmPassword")
                    .addConstraintViolation();
        }
        return matches;
    }
}
