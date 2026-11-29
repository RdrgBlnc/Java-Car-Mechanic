package com.carworkshop.security;

import com.carworkshop.controller.ApiHeaders;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;

/**
 * Temporary implementation: the caller says who they are with the {@code X-User-Id} header.
 * No header, a blank header, or code running outside an HTTP request (DataLoader, scheduled
 * reminders) all resolve to {@link UserContext#SYSTEM_USER}, exactly like before step B2.
 *
 * This only identifies the user; it does not check that the user exists or what they may do.
 * That is the job of {@link AccessPolicy}.
 */
@Component
public class HeaderUserContext implements UserContext {

    @Override
    public String currentUsername() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return SYSTEM_USER;
        }
        HttpServletRequest request = servletAttributes.getRequest();
        return normalize(request.getHeader(ApiHeaders.CURRENT_USER));
    }

    static String normalize(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return SYSTEM_USER;
        }
        return headerValue.trim().toLowerCase(Locale.ROOT);
    }
}
