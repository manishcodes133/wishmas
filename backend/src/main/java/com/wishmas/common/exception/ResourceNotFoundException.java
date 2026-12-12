package com.wishmas.common.exception;

/**
 * Thrown when a resource does not exist <em>or the caller may not know it exists</em>. Prefer this
 * over an access-denied error for organization/event resources the caller is not a member of, so
 * resource existence is not leaked.
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resource) {
        super(ErrorCode.RESOURCE_NOT_FOUND, resource + " not found");
    }
}
