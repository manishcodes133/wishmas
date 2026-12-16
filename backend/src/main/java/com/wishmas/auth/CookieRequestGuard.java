package com.wishmas.auth;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.config.WishmasProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * CSRF defence for the only endpoints that act on a cookie ({@code /auth/refresh}, {@code /auth/logout}).
 *
 * <p>Three independent layers: the cookie is {@code SameSite=Strict}; the request must carry a
 * custom header, which a cross-site page can only add through a CORS preflight that the origin
 * allow-list rejects; and, when the browser sends an {@code Origin}, it must be an allowed one.
 * Every other endpoint authenticates with a bearer header, which browsers never attach on their own.
 */
@Component
public class CookieRequestGuard {

    public static final String CLIENT_HEADER = "X-Wishmas-Client";
    static final String CLIENT_HEADER_VALUE = "web";

    private final Set<String> allowedOrigins;

    CookieRequestGuard(WishmasProperties properties) {
        this.allowedOrigins = Set.copyOf(properties.cors().allowedOrigins());
    }

    public void verify(HttpServletRequest request) {
        if (!CLIENT_HEADER_VALUE.equals(request.getHeader(CLIENT_HEADER))) {
            throw rejected();
        }
        String origin = request.getHeader("Origin");
        if (origin != null && !allowedOrigins.contains(origin)) {
            throw rejected();
        }
    }

    private static ApiException rejected() {
        return new ApiException(ErrorCode.ACCESS_DENIED, "This request was not accepted");
    }
}
