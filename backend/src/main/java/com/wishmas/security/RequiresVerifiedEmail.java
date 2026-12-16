package com.wishmas.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller (or handler method) as a protected participation action: the caller must have
 * a verified e-mail address. Unverified users receive {@code 403 EMAIL_NOT_VERIFIED}.
 *
 * <p>Put it on every endpoint that joins events, edits wishlists, chats, draws, and so on. The
 * check reads the database (not the token), so verifying takes effect immediately.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresVerifiedEmail {}
