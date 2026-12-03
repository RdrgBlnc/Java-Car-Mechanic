package com.carworkshop.security;

import com.carworkshop.controller.ApiHeaders;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;

/**
 * Says who is making the current request.
 * <ul>
 *   <li>REST API: the caller sends the {@code X-User-Id} header.</li>
 *   <li>Web pages: the user signs in on {@code /login}; the username is kept in the HTTP session
 *       ({@link #SESSION_USER}). The header wins when both are present.</li>
 * </ul>
 * No header and no signed-in user, or code running outside an HTTP request (DataLoader, scheduled
 * reminders), resolve to {@link UserContext#SYSTEM_USER}, exactly like before step B2.
 *
 * This only identifies the user; it does not check that the user exists or what they may do.
 * That is the job of {@link AccessPolicy}.
 */
@Component
public class HeaderUserContext implements UserContext {

    /** Session attribute that holds the username of the user signed in on the web pages. */
    public static final String SESSION_USER = "workshopUser";

    @Override
    public String currentUsername() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return SYSTEM_USER;
        }
        HttpServletRequest request = servletAttributes.getRequest();
        String header = request.getHeader(ApiHeaders.CURRENT_USER);
        if (header != null && !header.isBlank()) {
            return normalize(header);
        }
        HttpSession session = request.getSession(false);
        Object signedIn = session != null ? session.getAttribute(SESSION_USER) : null;
        return normalize(signedIn instanceof String username ? username : null);
    }

    static String normalize(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return SYSTEM_USER;
        }
        return headerValue.trim().toLowerCase(Locale.ROOT);
    }
}
