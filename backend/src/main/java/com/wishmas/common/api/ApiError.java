package com.wishmas.common.api;

import com.wishmas.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * The single error body returned by every Wishmas API endpoint.
 *
 * <p>Successful responses are NOT wrapped: a resource is returned as-is and a collection as
 * {@link PageResponse}. Only errors use this envelope, so clients can branch on {@code code}
 * (stable, machine-readable) and show {@code message} (human-readable, safe to display).
 */
@Schema(name = "ApiError", description = "Standard error response")
public record ApiError(
        @Schema(example = "2026-12-12T10:15:30Z") Instant timestamp,
        @Schema(example = "400") int status,
        @Schema(example = "VALIDATION_FAILED") String code,
        @Schema(example = "Request validation failed") String message,
        @Schema(example = "/api/v1/events") String path,
        @Schema(description = "Correlation id; also returned in the X-Request-Id header")
        String requestId,
        @Schema(description = "Present only for validation errors") List<FieldViolation> errors) {

    public static ApiError of(
            ErrorCode code, String message, String path, String requestId, List<FieldViolation> errors) {
        return new ApiError(
                Instant.now(),
                code.status().value(),
                code.name(),
                message,
                path,
                requestId,
                errors == null || errors.isEmpty() ? null : List.copyOf(errors));
    }

    public static ApiError of(ErrorCode code, String message, String path, String requestId) {
        return of(code, message, path, requestId, null);
    }

    /** A single invalid field or parameter. */
    @Schema(name = "FieldViolation")
    public record FieldViolation(
            @Schema(example = "name") String field,
            @Schema(example = "must not be blank") String message) {}
}
