package com.aniketfitness.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Routes all Thymeleaf UI pages (Public, Auth, Trainer, and Client)
 * so the complete UI can be previewed and navigated in Eclipse without
 * requiring database setup yet.
 */
@Controller
public class ViewController {

    // =========================================================================
    // PUBLIC & AUTH ROUTES
    // =========================================================================

    @GetMapping({"/", "/index"})
    public String index(Model model) {
        model.addAttribute("activePage", "index");
        return "index";
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("activePage", "login");
        return "login";
    }

    @GetMapping("/register")
    public String register(Model model) {
        model.addAttribute("activePage", "register");
        return "register";
    }

    @GetMapping("/offline")
    public String offline() {
        return "offline";
    }

    @GetMapping("/public/about")
    public String publicAbout(Model model) {
        model.addAttribute("activePage", "about");
        return "public/about";
    }

    @GetMapping("/public/fitness-mindset")
    public String publicMindset(Model model) {
        model.addAttribute("activePage", "mindset");
        return "public/fitness-mindset";
    }

    @GetMapping("/public/contact")
    public String publicContact(Model model) {
        model.addAttribute("activePage", "contact");
        return "public/contact";
    }

    // =========================================================================
    // TRAINER ROUTES
    // =========================================================================

    @GetMapping("/trainer/dashboard")
    public String trainerDashboard(Model model) {
        model.addAttribute("activePage", "trainer-dashboard");
        return "trainer/dashboard";
    }

    @GetMapping("/trainer/clients")
    public String trainerClients(Model model) {
        model.addAttribute("activePage", "trainer-clients");
        return "trainer/clients";
    }

    @GetMapping("/trainer/client-details")
    public String trainerClientDetails(Model model) {
        model.addAttribute("activePage", "trainer-clients");
        return "trainer/client-details";
    }

    @GetMapping("/trainer/exercise-library")
    public String trainerExerciseLibrary(Model model) {
        model.addAttribute("activePage", "trainer-exercises");
        return "trainer/exercise-library";
    }

    @GetMapping("/trainer/workout-builder")
    public String trainerWorkoutBuilder(Model model) {
        model.addAttribute("activePage", "trainer-builder");
        return "trainer/workout-builder";
    }

    @GetMapping("/trainer/workout-schedule")
    public String trainerWorkoutSchedule(Model model) {
        model.addAttribute("activePage", "trainer-schedule");
        return "trainer/workout-schedule";
    }

    @GetMapping("/trainer/attendance")
    public String trainerAttendance(Model model) {
        model.addAttribute("activePage", "trainer-attendance");
        return "trainer/attendance";
    }

    @GetMapping("/trainer/analytics")
    public String trainerAnalytics(Model model) {
        model.addAttribute("activePage", "trainer-analytics");
        return "trainer/analytics";
    }

    @GetMapping("/trainer/video-library")
    public String trainerVideoLibrary(Model model) {
        model.addAttribute("activePage", "trainer-videos");
        return "trainer/video-library";
    }

    // =========================================================================
    // CLIENT ROUTES
    // =========================================================================

    @GetMapping("/client/dashboard")
    public String clientDashboard(Model model) {
        model.addAttribute("activePage", "client-dashboard");
        return "client/dashboard";
    }

    @GetMapping("/client/workout-schedule")
    public String clientWorkoutSchedule(Model model) {
        model.addAttribute("activePage", "client-schedule");
        return "client/workout-schedule";
    }

    @GetMapping("/client/workout-session")
    public String clientWorkoutSession(Model model) {
        model.addAttribute("activePage", "client-workout");
        return "client/workout-session";
    }

    @GetMapping("/client/exercise-performance")
    public String clientExercisePerformance(Model model) {
        model.addAttribute("activePage", "client-workout");
        return "client/exercise-performance";
    }

    @GetMapping("/client/workout-history")
    public String clientWorkoutHistory(Model model) {
        model.addAttribute("activePage", "client-progress");
        return "client/workout-history";
    }

    @GetMapping("/client/my-progress")
    public String clientMyProgress(Model model) {
        model.addAttribute("activePage", "client-progress");
        return "client/my-progress";
    }

    @GetMapping("/client/measurements")
    public String clientMeasurements(Model model) {
        model.addAttribute("activePage", "client-progress");
        return "client/measurements";
    }

    @GetMapping("/client/progress-photos")
    public String clientProgressPhotos(Model model) {
        model.addAttribute("activePage", "client-progress");
        return "client/progress-photos";
    }

    @GetMapping("/client/health-reports")
    public String clientHealthReports(Model model) {
        model.addAttribute("activePage", "client-progress");
        return "client/health-reports";
    }

    @GetMapping("/client/shared-videos")
    public String clientSharedVideos(Model model) {
        model.addAttribute("activePage", "client-videos");
        return "client/shared-videos";
    }

    @GetMapping("/client/attendance")
    public String clientAttendance(Model model) {
        model.addAttribute("activePage", "client-attendance");
        return "client/attendance";
    }

    @GetMapping("/client/notifications")
    public String clientNotifications(Model model) {
        model.addAttribute("activePage", "client-notifications");
        return "client/notifications";
    }

    @GetMapping("/client/profile")
    public String clientProfile(Model model) {
        model.addAttribute("activePage", "client-profile");
        return "client/profile";
    }
}
