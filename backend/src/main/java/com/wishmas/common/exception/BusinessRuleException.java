package com.wishmas.common.exception;

/**
 * The request is well-formed but violates a domain rule, e.g. "matching cannot run before the
 * wishlist deadline". Mapped to 422 Unprocessable Content.
 */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }
}
