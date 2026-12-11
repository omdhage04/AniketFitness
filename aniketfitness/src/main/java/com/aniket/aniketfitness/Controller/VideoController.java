package com.aniket.aniketfitness.Controller;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.aniket.aniketfitness.Service.VideoService;
import com.aniket.aniketfitness.repository.TrainerClientRepository;

import jakarta.servlet.http.HttpSession;

@Controller
public class VideoController {

    private final VideoService videoService;
    private final TrainerClientRepository trainerClientRepository;

    public VideoController(
            VideoService videoService,
            TrainerClientRepository trainerClientRepository
    ) {
        this.videoService = videoService;
        this.trainerClientRepository = trainerClientRepository;
    }

    // =====================================================
    // TRAINER VIDEO LIBRARY PAGE
    // =====================================================

    @GetMapping("/trainer/video-library")
    public String trainerVideoLibrary(
            HttpSession session,
            Model model
    ) {

        UUID userId = requireStaff(session);

        String role = (String) session.getAttribute("AUTH_ROLE");

        model.addAttribute(
                "videos",
                videoService.getTrainerVideos(userId)
        );

        model.addAttribute(
                "clients",
                role.equals("ADMIN")
                        ? trainerClientRepository.findAllClients()
                        : trainerClientRepository.findAssignedClients(userId)
        );

        model.addAttribute(
                "staffName",
                session.getAttribute("AUTH_NAME")
        );
        model.addAttribute("adminMode", "ADMIN".equals(role));
        model.addAttribute("pageTitle", "ADMIN".equals(role) ? "Admin Video Library" : "Exercise Video Library");
        model.addAttribute("pageSubtitle", "ADMIN".equals(role)
                ? "Post YouTube videos and share them with clients"
                : "YouTube videos and private 24-hour client sharing");

        return "trainer/video-library";
    }

    @GetMapping("/admin/video-library")
    public String adminVideoLibrary(HttpSession session, Model model) {
        UUID adminId = requireAdmin(session);
        model.addAttribute("videos", videoService.getTrainerVideos(adminId));
        model.addAttribute("clients", trainerClientRepository.findAllClients());
        model.addAttribute("staffName", session.getAttribute("AUTH_NAME"));
        model.addAttribute("adminMode", true);
        model.addAttribute("pageTitle", "Admin Video Library");
        model.addAttribute("pageSubtitle", "Post YouTube videos and share them with clients");
        return "trainer/video-library";
    }

    // =====================================================
    // ADD VIDEO
    // =====================================================

    @PostMapping("/trainer/videos")
    public String addVideo(
            @RequestParam String title,
            @RequestParam(required = false) String muscleGroup,
            @RequestParam String youtubeUrl,
            HttpSession session,
            RedirectAttributes redirect
    ) {

        UUID staffId = requireStaff(session);

        try {

            videoService.addVideo(
                    staffId,
                    title,
                    muscleGroup,
                    youtubeUrl
            );

            redirect.addFlashAttribute(
                    "success",
                    "YouTube video added successfully."
            );

        } catch (IllegalArgumentException
                 | IllegalStateException ex) {

            redirect.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/trainer/video-library";
    }

    @PostMapping("/admin/videos")
    public String addAdminVideo(
            @RequestParam String title,
            @RequestParam(required = false) String muscleGroup,
            @RequestParam String youtubeUrl,
            HttpSession session,
            RedirectAttributes redirect
    ) {
        UUID adminId = requireAdmin(session);
        try {
            videoService.addVideo(adminId, title, muscleGroup, youtubeUrl);
            redirect.addFlashAttribute("success", "YouTube video added successfully.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/video-library";
    }

    // =====================================================
    // SHARE VIDEO WITH CLIENT
    // =====================================================

    @PostMapping("/trainer/videos/{videoId}/share")
    public String shareVideo(
            @PathVariable UUID videoId,
            @RequestParam UUID clientId,
            HttpSession session,
            RedirectAttributes redirect
    ) {

        UUID staffId = requireStaff(session);

        try {

            videoService.shareVideo(
                    staffId,
                    videoId,
                    clientId
            );

            redirect.addFlashAttribute(
                    "success",
                    "Video shared successfully for 24 hours."
            );

        } catch (IllegalArgumentException
                 | IllegalStateException ex) {

            redirect.addFlashAttribute(
                    "error",
                    ex.getMessage()
            );
        }

        return "redirect:/trainer/video-library";
    }

    @PostMapping("/admin/videos/{videoId}/share")
    public String shareAdminVideo(
            @PathVariable UUID videoId,
            @RequestParam UUID clientId,
            HttpSession session,
            RedirectAttributes redirect
    ) {
        UUID adminId = requireAdmin(session);
        try {
            videoService.shareVideo(adminId, videoId, clientId);
            redirect.addFlashAttribute("success", "Video shared successfully for 24 hours.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/video-library";
    }

    // =====================================================
    // CLIENT SHARED VIDEOS PAGE
    // =====================================================

    @GetMapping("/client/shared-videos")
    public String clientVideos(
            HttpSession session,
            Model model
    ) {

        UUID clientId = requireClient(session);

        model.addAttribute(
                "videos",
                videoService.getClientVideos(clientId)
        );

        return "client/shared-videos";
    }

    // =====================================================
    // SERVER-VERIFIED PLAYBACK
    // =====================================================

    @GetMapping("/client/shared-videos/{shareId}/play")
    @ResponseBody
    public Map<String, String> playVideo(
            @PathVariable UUID shareId,
            HttpSession session
    ) {

        UUID clientId = requireClient(session);

        try {

            String youtubeId = videoService.getPlayableVideo(
                    clientId,
                    shareId
            );

            return Map.of("youtubeId", youtubeId);

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    ex.getMessage()
            );
        }
    }

    // =====================================================
    // SESSION AUTHORIZATION
    // =====================================================

    private UUID requireStaff(HttpSession session) {

        UUID id = requireUser(session);

        String role = (String) session.getAttribute("AUTH_ROLE");

        if (!"TRAINER".equals(role)
                && !"ADMIN".equals(role)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN
            );
        }

        return id;
    }

    private UUID requireAdmin(HttpSession session) {
        UUID id = requireUser(session);
        if (!"ADMIN".equals(session.getAttribute("AUTH_ROLE"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return id;
    }

    private UUID requireClient(HttpSession session) {

        UUID id = requireUser(session);

        String role = (String) session.getAttribute("AUTH_ROLE");

        if (!"CLIENT".equals(role)
                && !"ADMIN".equals(role)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN
            );
        }

        return id;
    }

    private UUID requireUser(HttpSession session) {

        if (session == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }

        Object value = session.getAttribute("AUTH_USER_ID");

        if (!(value instanceof String userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }

        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }
    }
}
