package com.carworkshop.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Every REST call under {@code /api} needs a known, active user (the {@code X-User-Id} header or a web
 * sign-in), reads included. Without one, {@link AccessPolicy#requireCurrentUser()} throws
 * {@code UnauthorizedActionException}, which {@code GlobalExceptionHandler} turns into the usual 403 JSON body.
 *
 * This only answers "is somebody signed in?". What each role may do is still checked in the services.
 * The check sits here, in front of the API, rather than in every service read method because those methods
 * are also used by code that runs without a user (DataLoader at start-up, the scheduled reminders).
 *
 * The policy is looked up lazily so {@code @WebMvcTest} slices without it can still start.
 */
public class ApiSignInInterceptor implements HandlerInterceptor {

    private final ObjectProvider<AccessPolicy> accessPolicy;

    public ApiSignInInterceptor(ObjectProvider<AccessPolicy> accessPolicy) {
        this.accessPolicy = accessPolicy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        AccessPolicy policy = accessPolicy.getIfAvailable();
        if (policy != null) {
            policy.requireCurrentUser();
        }
        return true;
    }
}
