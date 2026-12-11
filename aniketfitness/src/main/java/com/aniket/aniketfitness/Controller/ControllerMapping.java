package com.aniket.aniketfitness.Controller;

import org.springframework.ui.Model;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpServletRequest;

/** Routes application pages to their matching Thymeleaf templates. */
@Controller
public class ControllerMapping {

    @GetMapping({
        "/",
        "/login",
        "/register",
        "/offline",
        "/public/about",
        "/public/contact",
        "/public/fitness-mindset",
        "/client/exercise-performance",
        "/client/notifications",
        "/client/workout-history",
        "/trainer/analytics",
        "/trainer/attendance",
        "/trainer/client-details",
        "/trainer/clients",
        "/trainer/dashboard",
        "/trainer/exercise-library",
        "/trainer/workout-builder",
        "/trainer/workout-schedule"
    })
    public String page(HttpServletRequest request, Model model) {
        String path = request.getServletPath();
        if ("/trainer/dashboard".equals(path)) {
            var session = request.getSession(false);
            Object role = session == null ? null : session.getAttribute("AUTH_ROLE");
            boolean admin = "ADMIN".equals(role);
            model.addAttribute("dashboardTitle", admin ? "Admin Dashboard" : "Trainer Dashboard");
            model.addAttribute("dashboardSubtitle", admin
                    ? "Manage the training video library and client access"
                    : "Overview of active clients, scheduled workouts & attendance");
        }
        return (path == null || path.isEmpty() || "/".equals(path)) ? "index" : path.substring(1);
    }
}
