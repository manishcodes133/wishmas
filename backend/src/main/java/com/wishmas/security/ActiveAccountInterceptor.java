package com.wishmas.security;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.users.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Rejects every authenticated request from an account that is no longer ACTIVE (for example
 * suspended by a platform admin), so a suspension takes effect at once instead of when the
 * short-lived access token expires. One primary-key lookup per request.
 */
@Component
class ActiveAccountInterceptor implements HandlerInterceptor {

    private final UserRepository users;

    ActiveAccountInterceptor(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt && !users.isActiveById(CurrentUser.id(jwt))) {
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED, "This account is suspended. Contact Wishmas support.");
        }
        return true;
    }
}
