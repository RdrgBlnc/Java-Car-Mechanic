package com.carworkshop.controller;

import com.carworkshop.model.AppUser;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.security.HeaderUserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Sign-in for the web pages. The user picks one of the workshop's users (one per role in the demo data);
 * the username is kept in the HTTP session and {@link HeaderUserContext} reads it from there, so the
 * services check roles exactly as they do for the {@code X-User-Id} header of the REST API.
 *
 * There are no passwords: this is the same trust level as the header, chosen for the demo.
 * Spring Security with passwords is listed as future work in the report.
 */
@Controller
public class WebLoginController {

    private static final Logger log = LoggerFactory.getLogger(WebLoginController.class);

    private final AppUserRepository users;

    public WebLoginController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping("/login")
    public String loginPage(Model model) {
        List<AppUser> active = users.findAll().stream()
                .filter(AppUser::isActive)
                .sorted(Comparator.comparing((AppUser user) -> user.getRole().name())
                        .thenComparing(AppUser::getUsername))
                .toList();
        model.addAttribute("users", active);
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam(required = false) String username, HttpServletRequest request,
                        RedirectAttributes redirect) {
        String wanted = WebForms.text(username);
        Optional<AppUser> user = wanted == null ? Optional.empty()
                : users.findByUsername(wanted.toLowerCase(Locale.ROOT)).filter(AppUser::isActive);
        if (user.isEmpty()) {
            redirect.addFlashAttribute("error", "Choose one of the active users to sign in");
            return "redirect:/login";
        }
        // A new session on every sign-in, so an old session id cannot be reused (session fixation)
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        request.getSession(true).setAttribute(HeaderUserContext.SESSION_USER, user.get().getUsername());
        log.info("Web sign-in: {} ({})", user.get().getUsername(), user.get().getRole());
        redirect.addFlashAttribute("message", "Signed in as " + user.get().getFullName()
                + " (" + user.get().getRole() + ")");
        return "redirect:/dashboard";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request, RedirectAttributes redirect) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        redirect.addFlashAttribute("message", "Signed out");
        return "redirect:/login";
    }
}
