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
        "/client/exercise-performance",
        "/client/notifications",
        "/client/profile",
        "/client/shared-videos",
        "/client/workout-history",
        "/client/workout-schedule",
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
