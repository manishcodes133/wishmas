package com.wishmas.common.exception;

/** The request conflicts with the current state of a resource (duplicate, stale version, ...). */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
