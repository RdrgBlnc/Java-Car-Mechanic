package com.carworkshop.controller;

/**
 * Until step B2 (UserContext) is done, the caller says who they are with this header,
 * e.g. "X-User-Id: reception1". It is used for the audit log.
 * When B2 or Spring Security (D7) is ready, controllers read the user from there instead.
 */
public final class ApiHeaders {

    public static final String CURRENT_USER = "X-User-Id";
    public static final String DEFAULT_USER = "system";

    private ApiHeaders() {
    }
}
