package com.carworkshop.security;

import com.carworkshop.controller.ApiHeaders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class HeaderUserContextTest {

    private final HeaderUserContext userContext = new HeaderUserContext();

    private void requestWithHeader(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (value != null) {
            request.addHeader(ApiHeaders.CURRENT_USER, value);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void readsTheUsernameFromTheHeaderInLowerCase() {
        requestWithHeader("  Reception1 ");

        assertThat(userContext.currentUsername()).isEqualTo("reception1");
        assertThat(userContext.isSystem()).isFalse();
    }

    @Test
    void missingOrBlankHeaderMeansSystem() {
        requestWithHeader(null);
        assertThat(userContext.currentUsername()).isEqualTo(UserContext.SYSTEM_USER);

        requestWithHeader("   ");
        assertThat(userContext.isSystem()).isTrue();
    }

    @Test
    void outsideAnHttpRequestTheUserIsSystem() {
        assertThat(userContext.currentUsername()).isEqualTo(UserContext.SYSTEM_USER);
    }

    @Test
    void withoutHeader_usesTheUserSignedInOnTheWebPages() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(HeaderUserContext.SESSION_USER, "Finance1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(userContext.currentUsername()).isEqualTo("finance1");
    }

    @Test
    void headerWinsOverTheSignedInUser() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(HeaderUserContext.SESSION_USER, "finance1");
        request.addHeader(ApiHeaders.CURRENT_USER, "admin1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(userContext.currentUsername()).isEqualTo("admin1");
    }
}
