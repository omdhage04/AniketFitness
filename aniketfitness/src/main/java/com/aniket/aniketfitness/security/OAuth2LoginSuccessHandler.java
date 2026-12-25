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
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Handles successful Google OAuth2 logins by provisioning or loading the user
 * account, storing profile metadata in the HTTP session, and routing by role.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final UserRepository userRepository;

    public OAuth2LoginSuccessHandler(UserRepository userRepository) {
        this.userRepository = userRepository;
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
        boolean createdNewUser = false;
        if (email != null && !email.isBlank()) {
            try {
                var existing = userRepository.findByEmailIgnoreCase(email);
                if (existing.isPresent()) {
                    user = existing.get();
                } else {
                    User created = new User();
                    created.setEmail(email);
                    created.setFullName((name != null && !name.isBlank()) ? name : email.split("@")[0]);
                    created.setRole(User.Role.CLIENT);
                    created.setIsActive(true);
                    user = userRepository.save(created);
                    createdNewUser = true;
                }
            } catch (DataAccessException ex) {
                log.warn("Could not persist OAuth user {}: {}", email, ex.getMessage());
            }
        }

        if (user == null || user.getId() == null) {
            response.sendRedirect(request.getContextPath() + "/register?error=oauth");
            return;
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            response.sendRedirect(request.getContextPath() + "/register?error=inactive");
            return;
        }

        boolean needsOnboarding = createdNewUser
                || (user.getRole() == User.Role.CLIENT
                && (user.getAge() == null || user.getPhone() == null || user.getPhone().isBlank()));

        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session = request.getSession(false);
        session.setMaxInactiveInterval(86400);
        session.setAttribute("loggedInUserEmail", user.getEmail());
        session.setAttribute("loggedInUserName", user.getFullName());
        session.setAttribute("loggedInUserRole", user.getRole().name());
        session.setAttribute("AUTH_EMAIL", user.getEmail());
        session.setAttribute("AUTH_NAME", user.getFullName());
        session.setAttribute("AUTH_ROLE", user.getRole().name());
        session.setAttribute("loggedInUserId", user.getId());
        session.setAttribute("AUTH_USER_ID", user.getId().toString());
        session.setAttribute("ONBOARDING_REQUIRED", needsOnboarding);
        if (picture != null) {
            session.setAttribute("loggedInUserPicture", picture);
        }

        String targetUrl;
        if (needsOnboarding) {
            targetUrl = "/complete-profile";
        } else if (user.getRole() == User.Role.TRAINER || user.getRole() == User.Role.ADMIN) {
            targetUrl = "/trainer/dashboard";
        } else {
            targetUrl = "/client/dashboard";
        }

        response.sendRedirect(request.getContextPath() + targetUrl);
    }
}
