package com.aniket.aniketfitness.security;

import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Handles successful Google OAuth2 logins by provisioning or loading the user
 * account, storing profile metadata in the HTTP session, and routing by role.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public OAuth2LoginSuccessHandler(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {
        OAuth2User oauthUser = (OAuth2User) authentication.getPrincipal();
        String email = oauthUser.getAttribute("email");
        String name = oauthUser.getAttribute("name");
        String picture = oauthUser.getAttribute("picture");

        User user = null;
        if (email != null && !email.isBlank()) {
            try {
                user = userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
                    User created = new User();
                    created.setEmail(email);
                    created.setFullName((name != null && !name.isBlank()) ? name : email.split("@")[0]);
                    created.setRole(User.Role.CLIENT);
                    created.setIsActive(true);
                    created.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
                    return userRepository.save(created);
                });
            } catch (DataAccessException ex) {
                log.warn("Could not persist OAuth user {}: {}", email, ex.getMessage());
            }
        }

        if (user == null || user.getId() == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=oauth");
            return;
        }

        HttpSession session = request.getSession(true);
        session.setAttribute("loggedInUserEmail", user.getEmail());
        session.setAttribute("loggedInUserName", user.getFullName());
        session.setAttribute("loggedInUserRole", user.getRole().name());
        session.setAttribute("AUTH_EMAIL", user.getEmail());
        session.setAttribute("AUTH_NAME", user.getFullName());
        session.setAttribute("AUTH_ROLE", user.getRole().name());
        session.setAttribute("loggedInUserId", user.getId());
        session.setAttribute("AUTH_USER_ID", user.getId().toString());
        if (picture != null) {
            session.setAttribute("loggedInUserPicture", picture);
        }

        String targetUrl = (user != null && (user.getRole() == User.Role.TRAINER || user.getRole() == User.Role.ADMIN))
                ? "/trainer/dashboard"
                : "/client/dashboard";

        response.sendRedirect(request.getContextPath() + targetUrl);
    }
}
