package com.wishmas.common.exception;

import com.wishmas.common.api.ApiError.FieldViolation;
import java.util.List;

/**
 * A validation failure that can only be detected with server state (e.g. "current password is
 * incorrect", "registration must close after it opens"). Rendered exactly like a Bean Validation
 * failure so clients handle one shape. Can carry several field errors at once.
 */
public class FieldValidationException extends ApiException {

    private final List<FieldViolation> violations;

    public FieldValidationException(String field, String message) {
        this(List.of(new FieldViolation(field, message)));
    }

    public FieldValidationException(List<FieldViolation> violations) {
        super(ErrorCode.VALIDATION_FAILED, violations.isEmpty() ? "Request validation failed" : violations.get(0).message());
        this.violations = List.copyOf(violations);
    }

    public String field() {
        return violations.isEmpty() ? null : violations.get(0).field();
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
