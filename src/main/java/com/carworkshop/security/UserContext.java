package com.carworkshop.security;

/**
 * Who is making the current request.
 *
 * Services and controllers depend on this interface only, never on how the user is identified.
 * Today {@link HeaderUserContext} reads the {@code X-User-Id} header; with Spring Security (step D7)
 * a new implementation can read the logged-in user instead, without changing any caller.
 */
public interface UserContext {

    /** Username used when nobody is identified (no header, or code running outside a request). */
    String SYSTEM_USER = "system";

    /** The current username, lower case. Never null: {@link #SYSTEM_USER} when unknown. */
    String currentUsername();

    /** True when no real user is identified (anonymous request or background task). */
    default boolean isSystem() {
        return SYSTEM_USER.equals(currentUsername());
    }
}
