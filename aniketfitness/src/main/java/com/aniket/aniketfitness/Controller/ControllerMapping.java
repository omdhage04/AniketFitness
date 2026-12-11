package com.aniket.aniketfitness.Controller;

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
        "/client/attendance",
        "/client/exercise-performance",
        "/client/notifications",
        "/client/profile",
        "/client/progress-photos",
        "/client/shared-videos",
        "/client/workout-history",
        "/client/workout-schedule",
        "/trainer/analytics",
        "/trainer/attendance",
        "/trainer/client-details",
        "/trainer/clients",
        "/trainer/dashboard",
        "/trainer/exercise-library",
        "/trainer/workout-builder",
        "/trainer/workout-schedule"
    })
    public String page(HttpServletRequest request) {
        String path = request.getServletPath();
        return "/".equals(path) ? "index" : path.substring(1);
    }
}
