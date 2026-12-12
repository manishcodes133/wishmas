package com.wishmas.security;

import com.wishmas.common.api.ApiError;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.web.RequestCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes {@link ApiError} bodies from the security filter chain, which runs before Spring MVC and
 * therefore cannot use {@code GlobalExceptionHandler}.
 */
@Component
class SecurityErrorWriter {

    private final JsonMapper jsonMapper;

    SecurityErrorWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code, String message)
            throws IOException {
        ApiError body = ApiError.of(
                code, message, request.getRequestURI(), MDC.get(RequestCorrelationFilter.MDC_KEY));
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
