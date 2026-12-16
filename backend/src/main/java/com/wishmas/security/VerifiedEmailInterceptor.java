package com.wishmas.security;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.users.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Enforces {@link RequiresVerifiedEmail}. Runs inside MVC, so errors use the standard ApiError. */
@Component
class VerifiedEmailInterceptor implements HandlerInterceptor {

    private final UserRepository users;

    VerifiedEmailInterceptor(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method) || !requiresVerifiedEmail(method)) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(ErrorCode.UNAUTHENTICATED, "Authentication is required");
        }
        if (!users.isVerifiedAndActive(CurrentUser.id(jwt))) {
            throw new ApiException(
                    ErrorCode.EMAIL_NOT_VERIFIED, "Verify your email address to use this feature");
        }
        return true;
    }

    private static boolean requiresVerifiedEmail(HandlerMethod method) {
        return AnnotatedElementUtils.hasAnnotation(method.getMethod(), RequiresVerifiedEmail.class)
                || AnnotatedElementUtils.hasAnnotation(method.getBeanType(), RequiresVerifiedEmail.class);
    }
}
