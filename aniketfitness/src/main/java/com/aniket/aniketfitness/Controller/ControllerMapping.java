package com.aniket.aniketfitness.Controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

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
        "/client/attendance",
        "/client/dashboard",
        "/client/exercise-performance",
        "/client/health-reports",
        "/client/measurements",
        "/client/my-progress",
        "/client/notifications",
        "/client/profile",
        "/client/progress-photos",
        "/client/shared-videos",
        "/client/workout-history",
        "/client/workout-schedule",
        "/client/workout-session",
        "/trainer/analytics",
        "/trainer/attendance",
        "/trainer/client-details",
        "/trainer/clients",
        "/trainer/dashboard",
        "/trainer/exercise-library",
        "/trainer/video-library",
        "/trainer/workout-builder",
        "/trainer/workout-schedule"
    })
    public String page(HttpServletRequest request) {
        String path = request.getServletPath();
        return "/".equals(path) ? "index" : path.substring(1);
    }
}
