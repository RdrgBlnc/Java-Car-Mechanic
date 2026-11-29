package com.carworkshop.controller;

/**
 * Until Spring Security (step D7), the caller says who they are with this header,
 * e.g. "X-User-Id: reception1".
 *
 * Controllers do not read it directly: {@link com.carworkshop.security.HeaderUserContext}
 * reads it behind the {@link com.carworkshop.security.UserContext} interface (step B2),
 * and {@link com.carworkshop.security.AccessPolicy} checks the user's role and specialty.
 */
public final class ApiHeaders {

    public static final String CURRENT_USER = "X-User-Id";
    /** Same value as UserContext.SYSTEM_USER: used when the header is missing. */
    public static final String DEFAULT_USER = "system";

    private ApiHeaders() {
    }
}
