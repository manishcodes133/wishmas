package com.wishmas.common.exception;

/**
 * Base class for expected, client-facing failures. The message is returned to the client, so it
 * must never contain secrets, internal identifiers of other users, or Secret Santa assignments.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode code;

    public ApiException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
