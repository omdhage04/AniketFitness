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
        if (!path.startsWith("/client/") && !path.startsWith("/trainer/")) return true;

        Object roleValue = request.getSession(false) == null ? null
            : request.getSession(false).getAttribute("AUTH_ROLE");
        if (!(roleValue instanceof String role)) {
            response.sendRedirect("/login?error=auth");
            return false;
        }
        boolean clientPage = path.startsWith("/client/");
        boolean authorized = clientPage
            ? role.equals("CLIENT") || role.equals("ADMIN")
            : role.equals("TRAINER") || role.equals("ADMIN");
        if (!authorized) {
            response.sendRedirect("/login?error=forbidden");
            return false;
        }
        return true;
    }
}
