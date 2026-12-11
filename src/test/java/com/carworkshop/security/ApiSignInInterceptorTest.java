package com.carworkshop.security;

import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiSignInInterceptorTest {

    @Mock ObjectProvider<AccessPolicy> provider;
    @Mock AccessPolicy accessPolicy;
    @Mock HttpServletRequest request;
    @Mock HttpServletResponse response;

    @Test
    void preHandle_letsASignedInUserThrough() {
        // Arrange
        when(provider.getIfAvailable()).thenReturn(accessPolicy);
        when(accessPolicy.requireCurrentUser()).thenReturn(mock(AppUser.class));
        ApiSignInInterceptor interceptor = new ApiSignInInterceptor(provider);

        // Act
        boolean proceed = interceptor.preHandle(request, response, new Object());

        // Assert
        assertTrue(proceed);
        verify(accessPolicy).requireCurrentUser();
    }

    @Test
    void preHandle_rejectsARequestWithoutAUser() {
        // Arrange
        when(provider.getIfAvailable()).thenReturn(accessPolicy);
        when(accessPolicy.requireCurrentUser())
                .thenThrow(new UnauthorizedActionException("This action requires a user"));
        ApiSignInInterceptor interceptor = new ApiSignInInterceptor(provider);

        // Act + Assert
        assertThrows(UnauthorizedActionException.class,
                () -> interceptor.preHandle(request, response, new Object()));
    }
}
