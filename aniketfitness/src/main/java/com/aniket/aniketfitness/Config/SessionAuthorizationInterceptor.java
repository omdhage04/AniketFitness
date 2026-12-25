package com.aniket.aniketfitness.Config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class SessionAuthorizationInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String path = request.getServletPath();
        var session = request.getSession(false);
        Object userIdValue = session == null ? null : session.getAttribute("AUTH_USER_ID");
        Object roleValue = session == null ? null : session.getAttribute("AUTH_ROLE");
        boolean isLoggedIn = userIdValue instanceof String uid && !uid.isBlank() && roleValue instanceof String;

        if ("/".equals(path) || "/login".equals(path) || "/register".equals(path)) {
            if (isLoggedIn) {
                String role = (String) roleValue;
                boolean onboarding = Boolean.TRUE.equals(session.getAttribute("ONBOARDING_REQUIRED")) && "CLIENT".equals(role);
                String target = onboarding
                    ? "/complete-profile"
                    : ("TRAINER".equals(role) || "ADMIN".equals(role))
                    ? "/trainer/dashboard" : "/client/dashboard";
                response.sendRedirect(target);
                return false;
            }
            return true;
        }

        if (!path.startsWith("/client/") && !path.startsWith("/trainer/")
                && !path.startsWith("/admin/") && !"/dashboard".equals(path)) {
            return true;
        }

        if (!isLoggedIn) {
            response.sendRedirect("/login?error=auth");
            return false;
        }

        if ("/dashboard".equals(path)) return true;

        String role = (String) roleValue;
        if (path.startsWith("/admin/")) {
            if (!"ADMIN".equals(role)) {
                response.sendRedirect("/login?error=forbidden");
                return false;
            }
            return true;
        }
        boolean clientPage = path.startsWith("/client/");
        boolean authorized = clientPage
            ? role.equals("CLIENT") || role.equals("TRAINER") || role.equals("ADMIN")
            : role.equals("TRAINER") || role.equals("ADMIN");
        if (!authorized) {
            response.sendRedirect("/login?error=forbidden");
            return false;
        }
        return true;
    }
}
