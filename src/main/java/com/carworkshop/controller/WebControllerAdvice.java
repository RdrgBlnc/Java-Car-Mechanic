package com.carworkshop.controller;

import com.carworkshop.exception.BusinessRuleException;
import com.carworkshop.exception.ConflictException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.ResourceNotFoundException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.exception.WorkshopException;
import com.carworkshop.model.AppUser;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * For the Thymeleaf pages only (the REST API keeps its JSON errors from GlobalExceptionHandler).
 * <ul>
 *   <li>Puts the signed-in user in every page, for the navigation bar.</li>
 *   <li>Shows a business error (unknown code, wrong role...) as an error page instead of JSON.</li>
 *   <li>Sends a visitor who is not signed in to the sign-in page instead of a 403 page.</li>
 * </ul>
 * The beans are looked up lazily so the {@code @WebMvcTest} slices, which do not have the
 * repositories, can still start.
 */
@ControllerAdvice(assignableTypes = {WebPageController.class, WebActionController.class,
        WebLoginController.class, DashboardController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class WebControllerAdvice {

    private static final Logger log = LoggerFactory.getLogger(WebControllerAdvice.class);

    private final ObjectProvider<UserContext> userContext;
    private final ObjectProvider<AppUserRepository> users;

    public WebControllerAdvice(ObjectProvider<UserContext> userContext, ObjectProvider<AppUserRepository> users) {
        this.userContext = userContext;
        this.users = users;
    }

    /** The signed-in user, or null (not signed in, unknown user, or a test slice without users). */
    @ModelAttribute("currentUser")
    public AppUser currentUser() {
        UserContext context = userContext.getIfAvailable();
        AppUserRepository repository = users.getIfAvailable();
        if (context == null || repository == null || context.isSystem()) {
            return null;
        }
        return repository.findByUsername(context.currentUsername()).orElse(null);
    }

    @ExceptionHandler(WorkshopException.class)
    public String workshopError(WorkshopException exception, HttpServletRequest request,
                                HttpServletResponse response, Model model) {
        AppUser signedIn = currentUser();
        if (exception instanceof UnauthorizedActionException && signedIn == null) {
            // Nobody is signed in: ask them to sign in. A signed-in user with the wrong role still gets the 403 page.
            RequestContextUtils.getOutputFlashMap(request).put("error", "Please sign in to continue");
            return "redirect:/login";
        }
        HttpStatus status = statusOf(exception);
        response.setStatus(status.value());
        model.addAttribute("status", status.value());
        model.addAttribute("error", status.getReasonPhrase());
        model.addAttribute("message", exception.getMessage());
        model.addAttribute("currentUser", signedIn);
        return "error-page";
    }

    static HttpStatus statusOf(WorkshopException exception) {
        if (exception instanceof ResourceNotFoundException) {
            return HttpStatus.NOT_FOUND;
        }
        if (exception instanceof ConflictException) {
            return HttpStatus.CONFLICT;
        }
        if (exception instanceof BusinessRuleException) {
            return HttpStatus.UNPROCESSABLE_ENTITY;
        }
        if (exception instanceof UnauthorizedActionException) {
            return HttpStatus.FORBIDDEN;
        }
        if (exception instanceof InvalidRequestException) {
            return HttpStatus.BAD_REQUEST;
        }
        log.warn("Unmapped business exception on a web page: {}", exception.getClass().getSimpleName());
        return HttpStatus.BAD_REQUEST;
    }
}
