package com.aniket.aniketfitness.Controller;

import com.aniket.aniketfitness.util.FileSecurityUtil;
import com.aniket.aniketfitness.Service.ClientDashboardQueryService;
import com.aniket.aniketfitness.Service.FileCompressionService;
import com.aniket.aniketfitness.Service.MonthlyWindowService;
import com.aniket.aniketfitness.Service.TrainerQueryService;
import com.aniket.aniketfitness.Service.VideoService;
import com.aniket.aniketfitness.Service.WebPushService;
import com.aniket.aniketfitness.dto.SharedVideoDto;
import com.aniket.aniketfitness.model.BodyMeasurement;
import com.aniket.aniketfitness.model.ClientAsset;
import com.aniket.aniketfitness.model.Membership;
import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.BodyMeasurementRepository;
import com.aniket.aniketfitness.repository.ClientAssetRepository;
import com.aniket.aniketfitness.repository.MembershipRepository;
import com.aniket.aniketfitness.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** JSON REST API serving real session-isolated data for the React client dashboard. */
@RestController
@RequestMapping("/api/client")
public class ClientApiController {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Path UPLOAD_ROOT = Paths.get("uploads", "client-assets");
    private static final Path AVATAR_ROOT = Paths.get("uploads", "avatars");
    private static final Path EXERCISE_ROOT = Paths.get("uploads", "exercises");
    private static final DateTimeFormatter DATE_HEADER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    private final UserRepository users;
    private final MembershipRepository memberships;
    private final BodyMeasurementRepository measurements;
    private final ClientAssetRepository assets;
    private final VideoService videoService;
    private final MonthlyWindowService windowService;
    private final FileCompressionService compressionService;
    private final ClientDashboardQueryService queryService;
    private final WebPushService webPushService;
    private final JdbcTemplate jdbc;
    private final boolean enforceMonthlyWindow;

    public ClientApiController(
        UserRepository users,
        MembershipRepository memberships,
        BodyMeasurementRepository measurements,
        ClientAssetRepository assets,
        VideoService videoService,
        MonthlyWindowService windowService,
        FileCompressionService compressionService,
        ClientDashboardQueryService queryService,
        WebPushService webPushService,
        JdbcTemplate jdbc,
        @Value("${app.monthly-window.enforce:true}") boolean enforceMonthlyWindow
    ) {
        this.users = users;
        this.memberships = memberships;
        this.measurements = measurements;
        this.assets = assets;
        this.videoService = videoService;
        this.windowService = windowService;
        this.compressionService = compressionService;
        this.queryService = queryService;
        this.webPushService = webPushService;
        this.jdbc = jdbc;
        this.enforceMonthlyWindow = enforceMonthlyWindow;
    }

    @GetMapping("/session")
    public ResponseEntity<Map<String, Object>> sessionStatus(HttpServletRequest request) {
        UUID userId = DashboardController.sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("authenticated", false));
        }
        User user = users.findById(userId).orElse(null);
        if (user == null) {
            return ResponseEntity.ok(Map.of("authenticated", false));
        }
        HttpSession session = request.getSession(false);
        boolean sessionFlag = session != null && Boolean.TRUE.equals(session.getAttribute("ONBOARDING_REQUIRED"));
        boolean needsOnboarding = sessionFlag && user.getRole() == User.Role.CLIENT;
        Map<String, Object> out = new HashMap<>();
        out.put("authenticated", true);
        out.put("role", user.getRole() != null ? user.getRole().name() : "CLIENT");
        out.put("needsOnboarding", needsOnboarding);
        if (needsOnboarding) {
            out.put("fullName", user.getFullName() != null ? user.getFullName() : "");
            out.put("email", user.getEmail() != null ? user.getEmail() : "");
        }
        return ResponseEntity.ok(out);
    }

    @PostMapping("/onboarding")
    public ResponseEntity<Map<String, Object>> completeOnboarding(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        User user = users.findById(uid).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Account not found."));
        }
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please complete your details."));
        }

        Integer age;
        try {
            age = Integer.parseInt(String.valueOf(body.get("age")).trim());
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid age between 10 and 120."));
        }
        if (age < 10 || age > 120) {
            return ResponseEntity.badRequest().body(Map.of("message", "Age must be between 10 and 120."));
        }

        String normalizedPhone = normalizePhone(body.get("phone"));
        if (normalizedPhone == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid 10-digit mobile number or international format (e.g. +919876543210)."));
        }

        String sex = body.get("gender") != null ? String.valueOf(body.get("gender")).trim() : "";
        if (sex.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please select your gender."));
        }
        if (sex.length() > 24) sex = sex.substring(0, 24);

        String medical = body.get("medicalConditions") != null ? String.valueOf(body.get("medicalConditions")).trim() : "";
        if (medical.isEmpty()) {
            medical = "None";
        }
        if (medical.length() > 1000) {
            medical = medical.substring(0, 1000);
        }

        user.setAge(age);
        user.setPhone(normalizedPhone);

        try {
            users.saveAndFlush(user);
            jdbc.update(
                "INSERT INTO client_profile (user_id, sex, medical_notes) VALUES (?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE sex = VALUES(sex), medical_notes = VALUES(medical_notes)",
                toBytes(uid), sex, medical
            );
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute("ONBOARDING_REQUIRED");
            }
            return ResponseEntity.ok(Map.of("ok", true, "redirect", "/client/dashboard"));
        } catch (DataAccessException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "This phone number is already linked to another account."));
        }
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard(HttpServletRequest request) {
        UUID userId = DashboardController.sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not authenticated"));
        }
        User user = users.findById(userId).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "User not found"));
        }

        ZoneId zone = resolveZone(user.getTimezone());
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate today = now.toLocalDate();
        byte[] uidBytes = toBytes(userId);

        HttpSession session = request.getSession(false);
        Object picObj = session == null ? null : session.getAttribute("loggedInUserPicture");
        String oauthAvatar = picObj instanceof String s && !s.isBlank() ? s : null;
        String customAvatar = resolveCustomAvatarUrl(userId);
        String avatarUrl = customAvatar != null ? customAvatar : oauthAvatar;

        Map<String, Object> profileMap = fetchClientProfile(user, uidBytes);

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", user.getId().toString());
        userMap.put("fullName", user.getFullName() != null ? user.getFullName() : "Member");
        userMap.put("firstName", firstName(user.getFullName()));
        userMap.put("email", user.getEmail() != null ? user.getEmail() : "");
        userMap.put("phone", user.getPhone() != null ? user.getPhone() : "");
        userMap.put("age", user.getAge());
        userMap.put("dob", profileMap.get("dob"));
        userMap.put("whatsappNumber", profileMap.get("whatsappNumber"));
        userMap.put("houseNo", profileMap.get("houseNo"));
        userMap.put("buildingName", profileMap.get("buildingName"));
        userMap.put("street", profileMap.get("street"));
        userMap.put("area", profileMap.get("area"));
        userMap.put("city", profileMap.get("city"));
        userMap.put("heightCm", profileMap.get("heightCm"));
        userMap.put("sex", profileMap.get("sex"));
        userMap.put("goals", profileMap.get("goals"));
        userMap.put("medicalNotes", profileMap.get("medicalNotes"));
        userMap.put("initials", initials(user.getFullName()));
        userMap.put("memberCode", "AF-" + user.getId().toString().substring(0, 4).toUpperCase(Locale.ROOT));
        userMap.put("avatarUrl", avatarUrl);
        userMap.put("role", user.getRole() != null ? user.getRole().name() : "CLIENT");

        Map<String, Object> todayMap = new HashMap<>();
        todayMap.put("dateLabel", DATE_HEADER.format(today));
        todayMap.put("greeting", greetingFor(now.toLocalTime()));
        todayMap.put("readiness", "Ready");

        Map<String, Object> membershipMap = queryService.buildMembership(userId, today);
        Map<String, Object> coachMap = queryService.buildCoach(uidBytes);
        Map<String, Object> workoutMap = buildTodayWorkout(uidBytes);
        Map<String, Object> progressMap = buildProgress(userId, uidBytes, workoutMap);

        List<SharedVideoDto> videos = Collections.emptyList();
        try {
            videos = videoService.getClientVideos(userId);
        } catch (DataAccessException ignored) { }

        List<Map<String, Object>> schedule = fetchWeeklySchedule(uidBytes);
        List<Map<String, Object>> workoutHistory = fetchWorkoutHistory(uidBytes);
        List<Map<String, Object>> measurementList = fetchMeasurements(userId);
        List<Map<String, Object>> photoList = fetchAssets(userId, ClientAsset.AssetType.PROGRESS_PHOTO);
        List<Map<String, Object>> reportList = fetchAssets(userId, ClientAsset.AssetType.HEALTH_REPORT);
        List<Map<String, Object>> notifications = fetchNotifications(uidBytes);

        Map<String, Object> response = new HashMap<>();
        response.put("user", userMap);
        response.put("today", todayMap);
        response.put("membership", membershipMap);
        response.put("coach", coachMap);
        response.put("todayWorkout", workoutMap);
        response.put("progress", progressMap);
        response.put("videos", videos);
        response.put("schedule", schedule);
        response.put("workoutHistory", workoutHistory);
        response.put("measurements", measurementList);
        response.put("photos", photoList);
        response.put("reports", reportList);
        response.put("notifications", notifications);
        LocalDate istToday = LocalDate.now(IST);
        response.put("windowOpen", windowService.isWindowOpen(istToday));
        response.put("nextWindowOpenLabel", windowService.nextOpenDateLabel(istToday));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/progress/weight")
    public ResponseEntity<Map<String, Object>> addWeight(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        ResponseEntity<Map<String, Object>> windowErr = checkMonthlyWindow("weight check-in");
        if (windowErr != null) return windowErr;
        Object raw = body != null ? body.get("weightKg") : null;
        BigDecimal weightKg;
        try {
            weightKg = new BigDecimal(String.valueOf(raw));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid weight in kg."));
        }
        if (weightKg.doubleValue() < 20 || weightKg.doubleValue() > 350) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid weight between 20 and 350 kg."));
        }
        BodyMeasurement m = new BodyMeasurement();
        m.setClientId(uid);
        m.setWeightKg(weightKg);
        measurements.save(m);
        return ResponseEntity.ok(Map.of("message", "Weight logged: " + weightKg + " kg"));
    }

    @PostMapping("/measurements")
    public ResponseEntity<Map<String, Object>> saveMeasurement(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        ResponseEntity<Map<String, Object>> windowErr = checkMonthlyWindow("body measurements");
        if (windowErr != null) return windowErr;
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter at least one measurement."));
        }
        BigDecimal weightKg = parseDecimal(body.get("weightKg"));
        BigDecimal armsCm = parseDecimal(body.get("armsCm"));
        BigDecimal chestCm = parseDecimal(body.get("chestCm"));
        BigDecimal waistCm = parseDecimal(body.get("waistCm"));
        BigDecimal hipsCm = parseDecimal(body.get("hipsCm"));
        BigDecimal thighsCm = parseDecimal(body.get("thighsCm"));

        if (weightKg == null && armsCm == null && chestCm == null && waistCm == null && hipsCm == null && thighsCm == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter at least one measurement value."));
        }
        if (weightKg != null && (weightKg.doubleValue() < 20 || weightKg.doubleValue() > 350)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Weight must be between 20 and 350 kg."));
        }
        if (!allNullOrPositive(armsCm, chestCm, waistCm, hipsCm, thighsCm)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Circumference measurements must be greater than 0."));
        }
        BodyMeasurement m = new BodyMeasurement();
        m.setClientId(uid);
        m.setWeightKg(weightKg);
        m.setArmsCm(armsCm);
        m.setChestCm(chestCm);
        m.setWaistCm(waistCm);
        m.setHipsCm(hipsCm);
        m.setThighsCm(thighsCm);
        Object notesRaw = body.get("notes");
        if (notesRaw != null && !String.valueOf(notesRaw).isBlank()) {
            m.setNotes(String.valueOf(notesRaw).trim());
        }
        measurements.save(m);
        return ResponseEntity.ok(Map.of("message", "Measurements saved."));
    }

    @PostMapping("/measurements/{id}/delete")
    public ResponseEntity<Map<String, Object>> deleteMeasurement(@PathVariable UUID id, HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        measurements.findByIdAndClientId(id, uid).ifPresent(measurements::delete);
        return ResponseEntity.ok(Map.of("message", "Measurement deleted."));
    }

    @PostMapping("/reports")
    public ResponseEntity<Map<String, Object>> uploadReport(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file,
        @RequestParam(required = false) String reportNote
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        String note = (reportNote != null && !reportNote.isBlank()) ? reportNote.trim() : "Health Report";
        return storeClientAsset(uid, file, ClientAsset.AssetType.HEALTH_REPORT, note);
    }

    @PostMapping("/reports/{id}/delete")
    public ResponseEntity<Map<String, Object>> deleteReport(@PathVariable UUID id, HttpServletRequest request) {
        return deleteClientAsset(id, request, ClientAsset.AssetType.HEALTH_REPORT, "Health report deleted.");
    }

    @PostMapping("/photos")
    public ResponseEntity<Map<String, Object>> uploadPhoto(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file,
        @RequestParam(defaultValue = "Front View") String viewLabel
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        ResponseEntity<Map<String, Object>> windowErr = checkMonthlyWindow("progress photos");
        if (windowErr != null) return windowErr;
        String contentType = file != null ? file.getContentType() : null;
        if (contentType != null && !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please upload an image file (JPG, PNG, WEBP)."));
        }
        String label = (viewLabel != null && !viewLabel.isBlank()) ? viewLabel.trim() : "Front View";
        return storeClientAsset(uid, file, ClientAsset.AssetType.PROGRESS_PHOTO, label);
    }

    @PostMapping("/photos/{id}/delete")
    public ResponseEntity<Map<String, Object>> deletePhoto(@PathVariable UUID id, HttpServletRequest request) {
        return deleteClientAsset(id, request, ClientAsset.AssetType.PROGRESS_PHOTO, "Progress photo deleted.");
    }

    private ResponseEntity<Map<String, Object>> storeClientAsset(
        UUID uid,
        MultipartFile file,
        ClientAsset.AssetType type,
        String description
    ) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please choose a valid file."));
        }
        try {
            String validationError = FileSecurityUtil.validateUpload(file, type == ClientAsset.AssetType.HEALTH_REPORT);
            if (validationError != null) {
                return ResponseEntity.badRequest().body(Map.of("message", validationError));
            }
            Path userDir = FileSecurityUtil.resolveContainedPath(UPLOAD_ROOT, UPLOAD_ROOT.resolve(uid.toString()));
            Files.createDirectories(userDir);
            String rawName = (file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
            String rawMime = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
            FileCompressionService.CompressedFile compressed =
                compressionService.compress(file.getBytes(), rawName, rawMime);

            String safeName = compressed.fileName().replaceAll("[^a-zA-Z0-9._-]", "_");
            Path target = FileSecurityUtil.resolveContainedPath(userDir, userDir.resolve(UUID.randomUUID() + "_" + safeName));
            Files.write(target, compressed.bytes());

            ClientAsset asset = new ClientAsset();
            asset.setClientId(uid);
            asset.setAssetType(type);
            asset.setObjectKey(target.toString());
            asset.setOriginalName(safeName);
            asset.setMimeType(compressed.mimeType());
            asset.setByteSize((long) compressed.bytes().length);
            asset.setCapturedAt(LocalDate.now(IST));
            asset.setDescription(description);
            assets.save(asset);
            long kb = Math.max(1, Math.round(compressed.bytes().length / 1024.0));
            return ResponseEntity.ok(Map.of("message", "Uploaded successfully (" + kb + " KB)."));
        } catch (IOException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Could not save file. Please try again."));
        }
    }

    private ResponseEntity<Map<String, Object>> deleteClientAsset(UUID id, HttpServletRequest request, ClientAsset.AssetType expectedType, String okMsg) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        assets.findByIdAndClientId(id, uid)
            .filter(asset -> asset.getAssetType() == expectedType)
            .ifPresent(asset -> {
                try {
                    Path safePath = FileSecurityUtil.resolveContainedPath(UPLOAD_ROOT, Paths.get(asset.getObjectKey()));
                    Files.deleteIfExists(safePath);
                } catch (IOException | SecurityException ignored) { }
                assets.delete(asset);
            });
        return ResponseEntity.ok(Map.of("message", okMsg));
    }

    @PostMapping("/schedule/{id}/update")
    public ResponseEntity<Map<String, Object>> updateSchedule(
        @PathVariable String id,
        @RequestBody Map<String, String> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        byte[] scheduleBytes = parseUuidBytes(id);
        if (scheduleBytes == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid schedule ID."));
        }
        String status = body != null ? body.get("status") : "CONFIRMED";
        String safeStatus = ("CONFIRMED".equals(status) || "UNAVAILABLE".equals(status)) ? status : "CONFIRMED";
        String note = body != null && body.get("clientNote") != null ? body.get("clientNote").trim() : "";
        try {
            jdbc.update(
                "UPDATE workout_schedule SET status = ?, client_note = ? WHERE id = ? AND client_id = ?",
                safeStatus, note, scheduleBytes, toBytes(uid)
            );
            return ResponseEntity.ok(Map.of("message", "Schedule updated to " + safeStatus));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not update schedule."));
        }
    }

    @PostMapping("/notifications/read")
    public ResponseEntity<Map<String, Object>> markNotificationsRead(HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        try {
            jdbc.update("UPDATE app_notification SET read_at = NOW(6) WHERE user_id = ? AND read_at IS NULL", toBytes(uid));
        } catch (DataAccessException ignored) { }
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @GetMapping("/videos/{shareId}/play")
    public ResponseEntity<Map<String, Object>> playSharedVideo(@PathVariable UUID shareId, HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        try {
            String youtubeId = videoService.getPlayableVideo(uid, shareId);
            return ResponseEntity.ok(Map.of("youtubeId", youtubeId));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/profile")
    public ResponseEntity<Map<String, Object>> updateProfile(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        User user = users.findById(uid).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "User not found."));
        }
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "No profile details submitted."));
        }

        String fullName = body.get("fullName") != null ? String.valueOf(body.get("fullName")).trim() : "";
        if (fullName.length() < 2 || fullName.length() > 120) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid full name (2–120 characters)."));
        }
        user.setFullName(fullName);

        Object ageObj = body.get("age");
        if (ageObj != null && !String.valueOf(ageObj).isBlank()) {
            try {
                int age = Integer.parseInt(String.valueOf(ageObj).trim());
                if (age < 10 || age > 120) {
                    return ResponseEntity.badRequest().body(Map.of("message", "Age must be between 10 and 120."));
                }
                user.setAge(age);
            } catch (NumberFormatException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid age."));
            }
        } else {
            user.setAge(null);
        }

        Object phoneObj = body.get("phone");
        String phone = phoneObj != null ? String.valueOf(phoneObj).trim() : "";
        if (!phone.isEmpty()) {
            String normalized = normalizePhone(phone);
            if (normalized == null) {
                return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid 10-digit phone number or E.164 format (e.g. +919876543210)."));
            }
            user.setPhone(normalized);
        } else {
            user.setPhone(null);
        }

        BigDecimal heightCm = parseDecimal(body.get("heightCm"));
        if (heightCm != null && (heightCm.doubleValue() < 30 || heightCm.doubleValue() > 300)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Height must be between 30 and 300 cm."));
        }
        String sex = body.get("sex") != null ? String.valueOf(body.get("sex")).trim() : null;
        if (sex != null && sex.length() > 24) sex = sex.substring(0, 24);
        String goals = body.get("goals") != null ? String.valueOf(body.get("goals")).trim() : null;
        if (goals != null && goals.length() > 1000) goals = goals.substring(0, 1000);
        String medicalNotes = body.get("medicalNotes") != null ? String.valueOf(body.get("medicalNotes")).trim() : null;
        if (medicalNotes != null && medicalNotes.length() > 1000) medicalNotes = medicalNotes.substring(0, 1000);

        LocalDate dob = null;
        Object dobObj = body.get("dob");
        if (dobObj != null && !String.valueOf(dobObj).isBlank()) {
            try {
                dob = LocalDate.parse(String.valueOf(dobObj).trim());
            } catch (Exception ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid date of birth."));
            }
        }

        Object whatsappObj = body.get("whatsappNumber");
        String whatsappRaw = whatsappObj != null ? String.valueOf(whatsappObj).trim() : "";
        String whatsappNumber = null;
        if (!whatsappRaw.isEmpty()) {
            whatsappNumber = normalizePhone(whatsappRaw);
            if (whatsappNumber == null) {
                return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid 10-digit WhatsApp number or E.164 format."));
            }
        }

        String houseNo = trimTo(body.get("houseNo"), 80);
        String buildingName = trimTo(body.get("buildingName"), 120);
        String street = trimTo(body.get("street"), 160);
        String area = trimTo(body.get("area"), 120);
        String city = trimTo(body.get("city"), 80);

        try {
            users.saveAndFlush(user);
            byte[] uidBytes = toBytes(uid);
            jdbc.update(
                "INSERT INTO client_profile (" +
                "user_id, date_of_birth, sex, whatsapp_number, house_no, building_name, street, area, city, height_cm, goals, medical_notes" +
                ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE " +
                "date_of_birth = VALUES(date_of_birth), sex = VALUES(sex), whatsapp_number = VALUES(whatsapp_number), " +
                "house_no = VALUES(house_no), building_name = VALUES(building_name), street = VALUES(street), " +
                "area = VALUES(area), city = VALUES(city), height_cm = VALUES(height_cm), goals = VALUES(goals), medical_notes = VALUES(medical_notes)",
                uidBytes,
                dob != null ? java.sql.Date.valueOf(dob) : null,
                (sex == null || sex.isEmpty()) ? null : sex,
                whatsappNumber,
                houseNo,
                buildingName,
                street,
                area,
                city,
                heightCm,
                (goals == null || goals.isEmpty()) ? null : goals,
                (medicalNotes == null || medicalNotes.isEmpty()) ? null : medicalNotes
            );
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("AUTH_NAME", user.getFullName());
                session.setAttribute("loggedInUserName", user.getFullName());
            }
            return ResponseEntity.ok(Map.of("message", "Profile updated."));
        } catch (DataAccessException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Could not update profile. Phone number may already be in use."));
        }
    }

    @PostMapping("/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        try {
            String validationError = FileSecurityUtil.validateUpload(file, false);
            if (validationError != null) {
                return ResponseEntity.badRequest().body(Map.of("message", validationError));
            }
            Path userAvatarDir = FileSecurityUtil.resolveContainedPath(AVATAR_ROOT, AVATAR_ROOT.resolve(uid.toString()));
            Files.createDirectories(userAvatarDir);
            String rawName = (file.getOriginalFilename() == null ? "avatar.jpg" : file.getOriginalFilename())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
            String rawMime = file.getContentType() != null ? file.getContentType() : "image/jpeg";
            FileCompressionService.CompressedFile compressed =
                compressionService.compress(file.getBytes(), rawName, rawMime);

            String ext = compressed.mimeType().contains("png") ? ".png"
                : compressed.mimeType().contains("webp") ? ".webp" : ".jpg";
            // Remove any prior avatar files for this user
            try (var stream = Files.list(userAvatarDir)) {
                stream.forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) { }
                });
            }
            Path target = FileSecurityUtil.resolveContainedPath(userAvatarDir, userAvatarDir.resolve("avatar" + ext));
            Files.write(target, compressed.bytes());
            long kb = Math.max(1, Math.round(compressed.bytes().length / 1024.0));
            return ResponseEntity.ok(Map.of(
                "message", "Profile photo updated (" + kb + " KB).",
                "avatarUrl", "/api/client/avatar?v=" + System.currentTimeMillis()
            ));
        } catch (IOException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Could not save profile photo."));
        }
    }

    @GetMapping("/avatar")
    public ResponseEntity<Resource> getAvatar(HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            Path avatarPath = findCustomAvatarPath(uid);
            if (avatarPath == null || !Files.exists(avatarPath)) {
                return ResponseEntity.notFound().build();
            }
            String name = avatarPath.getFileName().toString().toLowerCase(Locale.ROOT);
            MediaType mediaType = name.endsWith(".png") ? MediaType.IMAGE_PNG
                : name.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
            byte[] bytes = Files.readAllBytes(avatarPath);
            return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .body(new ByteArrayResource(bytes));
        } catch (IOException | SecurityException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    private ResponseEntity<Map<String, Object>> checkMonthlyWindow(String featureLabel) {
        if (!enforceMonthlyWindow) return null;
        LocalDate today = LocalDate.now(IST);
        if (windowService.isWindowOpen(today)) return null;
        String next = windowService.nextOpenDateLabel(today);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
            "message", "Monthly " + featureLabel + " is open only from the 1st to 5th of each month. Next window opens " + next + "."
        ));
    }

    private Path findCustomAvatarPath(UUID uid) {
        try {
            Path userAvatarDir = FileSecurityUtil.resolveContainedPath(AVATAR_ROOT, AVATAR_ROOT.resolve(uid.toString()));
            if (!Files.isDirectory(userAvatarDir)) return null;
            try (var stream = Files.list(userAvatarDir)) {
                return stream.filter(Files::isRegularFile).findFirst().orElse(null);
            }
        } catch (IOException | SecurityException ex) {
            return null;
        }
    }

    private String resolveCustomAvatarUrl(UUID uid) {
        Path p = findCustomAvatarPath(uid);
        if (p == null) return null;
        try {
            return "/api/client/avatar?v=" + Files.getLastModifiedTime(p).toMillis();
        } catch (IOException ex) {
            return "/api/client/avatar";
        }
    }

    @GetMapping("/coach-avatar/{coachId}")
    public ResponseEntity<Resource> getCoachAvatar(@PathVariable UUID coachId) {
        return serveImageFromDir(AVATAR_ROOT, coachId.toString());
    }

    @GetMapping("/exercises/{exerciseId}/photo")
    public ResponseEntity<Resource> getExercisePhoto(@PathVariable UUID exerciseId) {
        return serveImageFromDir(EXERCISE_ROOT, exerciseId.toString());
    }

    private ResponseEntity<Resource> serveImageFromDir(Path root, String subDir) {
        try {
            Path dir = FileSecurityUtil.resolveContainedPath(root, root.resolve(subDir));
            if (!Files.isDirectory(dir)) return ResponseEntity.notFound().build();
            Path imgPath;
            try (var stream = Files.list(dir)) {
                imgPath = stream.filter(Files::isRegularFile).findFirst().orElse(null);
            }
            if (imgPath == null || !Files.exists(imgPath)) return ResponseEntity.notFound().build();
            String name = imgPath.getFileName().toString().toLowerCase(Locale.ROOT);
            MediaType mediaType = name.endsWith(".png") ? MediaType.IMAGE_PNG
                : name.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
            byte[] bytes = Files.readAllBytes(imgPath);
            return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .body(new ByteArrayResource(bytes));
        } catch (IOException | SecurityException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/push/vapid-key")
    public ResponseEntity<Map<String, Object>> getVapidKey(HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        return ResponseEntity.ok(Map.of(
            "enabled", webPushService.isConfigured(),
            "publicKey", webPushService.getPublicKey()
        ));
    }

    @PostMapping("/push/subscribe")
    public ResponseEntity<Map<String, Object>> subscribePush(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subscription payload required."));
        }
        String endpoint = body.get("endpoint") != null ? String.valueOf(body.get("endpoint")).trim() : "";
        Object keysObj = body.get("keys");
        String p256dh = "";
        String auth = "";
        if (keysObj instanceof Map<?, ?> keys) {
            p256dh = keys.get("p256dh") != null ? String.valueOf(keys.get("p256dh")).trim() : "";
            auth = keys.get("auth") != null ? String.valueOf(keys.get("auth")).trim() : "";
        }
        if (endpoint.isBlank() || p256dh.isBlank() || auth.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid push subscription."));
        }
        webPushService.saveSubscription(uid, endpoint, p256dh, auth);
        return ResponseEntity.ok(Map.of("ok", true, "message", "Push notifications enabled."));
    }

    @PostMapping("/push/unsubscribe")
    public ResponseEntity<Map<String, Object>> unsubscribePush(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        String endpoint = body != null && body.get("endpoint") != null ? String.valueOf(body.get("endpoint")).trim() : "";
        if (!endpoint.isBlank()) {
            webPushService.removeSubscription(uid, endpoint);
        }
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("ok", true, "redirect", "/login"));
    }

    private Map<String, Object> buildTodayWorkout(byte[] uidBytes) {
        String scheduleId = "";
        String planIdHex = "";
        String title = "No Workout Scheduled";
        String subtitle = "Rest day or check your weekly schedule";
        int durationMin = 0;
        String scheduleTime = "Today";
        String status = "Pending";
        boolean alreadySubmitted = false;
        List<Map<String, Object>> exercises = new ArrayList<>();
        int completedExercises = 0;
        Map<String, Object> upcomingWorkout = null;

        try {
            List<Map<String, Object>> schedules = jdbc.queryForList(
                "SELECT BIN_TO_UUID(ws.id) AS schedule_id, BIN_TO_UUID(ws.plan_id) AS plan_id_str, " +
                "ws.plan_id, ws.duration_min, ws.status, TRIM(DATE_FORMAT(ws.scheduled_at, '%l:%i %p')) AS time_label, " +
                "COALESCE(wp.title, 'Assigned Workout') AS plan_title, " +
                "COALESCE(wp.notes, '') AS plan_desc " +
                "FROM workout_schedule ws LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                "WHERE ws.client_id = ? AND DATE(ws.scheduled_at) = CURDATE() ORDER BY ws.scheduled_at LIMIT 1",
                uidBytes
            );
            if (!schedules.isEmpty()) {
                Map<String, Object> row = schedules.get(0);
                scheduleId = String.valueOf(row.get("schedule_id"));
                planIdHex = row.get("plan_id_str") == null ? "" : String.valueOf(row.get("plan_id_str"));
                title = String.valueOf(row.get("plan_title"));
                String desc = row.get("plan_desc") != null ? String.valueOf(row.get("plan_desc")).trim() : "";
                subtitle = desc.isEmpty() ? "Scheduled for " + row.get("time_label") : desc;
                if (row.get("duration_min") instanceof Number n) durationMin = n.intValue();
                scheduleTime = String.valueOf(row.get("time_label"));
                status = String.valueOf(row.get("status"));

                byte[] planId = (byte[]) row.get("plan_id");
                if (planId != null) {
                    List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT BIN_TO_UUID(e.id) AS exercise_id, e.name AS exercise_name, " +
                        "COALESCE(e.muscle_group, '') AS muscle_group, " +
                        "wpe.target_sets, wpe.target_reps, COALESCE(wpe.rest_seconds, 90) AS rest_seconds, " +
                        "COALESCE(wpe.coach_notes, '') AS coach_notes, " +
                        "COALESCE((SELECT es.weight_kg FROM exercise_set es " +
                        "          JOIN workout_session s ON s.id = es.session_id " +
                        "          WHERE s.client_id = ? AND es.exercise_id = e.id " +
                        "          ORDER BY es.recorded_at DESC LIMIT 1), 0) AS last_weight_kg " +
                        "FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id " +
                        "WHERE wpe.plan_id = ? ORDER BY wpe.sort_order",
                        uidBytes, planId
                    );

                    Map<String, Map<String, Object>> todayLogged = new HashMap<>();
                    List<Map<String, Object>> loggedRows = jdbc.queryForList(
                        "SELECT BIN_TO_UUID(es.exercise_id) AS ex_id, COUNT(*) AS sets_done, " +
                        "MAX(es.reps) AS reps_done, MAX(es.weight_kg) AS weight_done " +
                        "FROM exercise_set es JOIN workout_session s ON s.id = es.session_id " +
                        "WHERE s.client_id = ? AND DATE(es.recorded_at) = CURDATE() " +
                        "GROUP BY es.exercise_id",
                        uidBytes
                    );
                    for (Map<String, Object> lr : loggedRows) {
                        todayLogged.put(String.valueOf(lr.get("ex_id")), lr);
                    }

                    for (Map<String, Object> r : rows) {
                        String exId = String.valueOf(r.get("exercise_id"));
                        String repsRaw = r.get("target_reps") != null ? String.valueOf(r.get("target_reps")).trim() : "10";
                        Map<String, Object> logged = todayLogged.get(exId);

                        Map<String, Object> ex = new HashMap<>();
                        ex.put("exerciseId", exId);
                        ex.put("name", String.valueOf(r.get("exercise_name")));
                        ex.put("muscleGroup", String.valueOf(r.get("muscle_group")));
                        ex.put("targetSets", ((Number) r.get("target_sets")).intValue());
                        ex.put("targetReps", parseTargetRepsInt(repsRaw));
                        ex.put("targetRepsLabel", repsRaw.isEmpty() ? "10" : repsRaw);
                        ex.put("targetWeightKg", r.get("last_weight_kg"));
                        ex.put("restSeconds", ((Number) r.get("rest_seconds")).intValue());
                        String exName = String.valueOf(r.get("exercise_name"));
                        ex.put("photoUrl", TrainerQueryService.resolveExercisePhotoUrl(exId, exName));
                        ex.put("coachNotes", String.valueOf(r.get("coach_notes")));
                        ex.put("loggedToday", logged != null);
                        if (logged != null) {
                            ex.put("loggedSets", ((Number) logged.get("sets_done")).intValue());
                            ex.put("loggedReps", ((Number) logged.get("reps_done")).intValue());
                            ex.put("loggedWeightKg", logged.get("weight_done"));
                        }
                        exercises.add(ex);
                    }
                }
            } else {
                List<Map<String, Object>> nextRows = jdbc.queryForList(
                    "SELECT BIN_TO_UUID(ws.id) AS schedule_id, DATE_FORMAT(ws.scheduled_at, '%a, %b %e') AS date_label, " +
                    "COALESCE(ws.duration_min, 45) AS duration_min, ws.status, " +
                    "COALESCE(wp.title, 'Assigned Workout') AS plan_title, COALESCE(wp.notes, '') AS plan_desc, " +
                    "ws.plan_id " +
                    "FROM workout_schedule ws LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                    "WHERE ws.client_id = ? AND DATE(ws.scheduled_at) > CURDATE() " +
                    "ORDER BY ws.scheduled_at ASC LIMIT 1",
                    uidBytes
                );
                if (!nextRows.isEmpty()) {
                    Map<String, Object> nr = nextRows.get(0);
                    upcomingWorkout = new HashMap<>();
                    upcomingWorkout.put("scheduleId", String.valueOf(nr.get("schedule_id")));
                    upcomingWorkout.put("title", String.valueOf(nr.get("plan_title")));
                    upcomingWorkout.put("dateLabel", String.valueOf(nr.get("date_label")));
                    upcomingWorkout.put("durationMin", nr.get("duration_min"));
                    upcomingWorkout.put("status", String.valueOf(nr.get("status")));
                    upcomingWorkout.put("notes", String.valueOf(nr.get("plan_desc")));
                    byte[] nextPlanId = (byte[]) nr.get("plan_id");
                    if (nextPlanId != null) {
                        List<Map<String, Object>> nextEx = jdbc.queryForList(
                            "SELECT e.name, wpe.target_sets AS targetSets, wpe.target_reps AS targetRepsLabel " +
                            "FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id " +
                            "WHERE wpe.plan_id = ? ORDER BY wpe.sort_order",
                            nextPlanId
                        );
                        upcomingWorkout.put("exercises", nextEx);
                    } else {
                        upcomingWorkout.put("exercises", Collections.emptyList());
                    }
                }
            }

            Number doneCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT es.exercise_id) FROM exercise_set es " +
                "JOIN workout_session s ON s.id = es.session_id " +
                "WHERE s.client_id = ? AND DATE(es.recorded_at) = CURDATE()",
                Number.class, uidBytes
            );
            completedExercises = doneCount == null ? 0 : doneCount.intValue();

            Number doneSessions = jdbc.queryForObject(
                "SELECT COUNT(*) FROM workout_session WHERE client_id = ? AND DATE(started_at) = CURDATE() AND completed_at IS NOT NULL",
                Number.class, uidBytes
            );
            alreadySubmitted = doneSessions != null && doneSessions.intValue() > 0;
        } catch (DataAccessException ignored) { }

        Map<String, Object> map = new HashMap<>();
        map.put("scheduleId", scheduleId);
        map.put("planId", planIdHex);
        map.put("title", title);
        map.put("subtitle", subtitle);
        map.put("durationMin", durationMin);
        map.put("scheduleTime", scheduleTime);
        map.put("status", status);
        map.put("alreadySubmitted", alreadySubmitted);
        map.put("completedExercises", completedExercises);
        map.put("totalExercises", exercises.size());
        map.put("exercises", exercises);
        map.put("upcomingWorkout", upcomingWorkout);
        return map;
    }

    private Map<String, Object> buildProgress(UUID userId, byte[] uidBytes, Map<String, Object> workoutMap) {
        long todayVolumeKg = 0L;
        int todaySets = 0;
        int streakDays = 0;
        int totalSessions = 0;
        long totalVolumeKg = 0L;
        int monthAttendanceDays = 0;

        try {
            Map<String, Object> volRow = jdbc.queryForMap(
                "SELECT COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) AS vol, COUNT(*) AS sets_cnt " +
                "FROM exercise_set es JOIN workout_session s ON s.id = es.session_id " +
                "WHERE s.client_id = ? AND DATE(es.recorded_at) = CURDATE()",
                uidBytes
            );
            todayVolumeKg = ((Number) volRow.get("vol")).longValue();
            todaySets = ((Number) volRow.get("sets_cnt")).intValue();

            Number streak = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT DATE(started_at)) FROM workout_session WHERE client_id = ? AND started_at >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)",
                Number.class, uidBytes
            );
            streakDays = streak == null ? 0 : streak.intValue();

            Number monthCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT DATE(started_at)) FROM workout_session " +
                "WHERE client_id = ? AND YEAR(started_at) = YEAR(CURDATE()) AND MONTH(started_at) = MONTH(CURDATE())",
                Number.class, uidBytes
            );
            monthAttendanceDays = monthCount == null ? 0 : monthCount.intValue();

            Number sessionsCnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM workout_session WHERE client_id = ?",
                Number.class, uidBytes
            );
            totalSessions = sessionsCnt == null ? 0 : sessionsCnt.intValue();

            Number allVol = jdbc.queryForObject(
                "SELECT COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) " +
                "FROM exercise_set es JOIN workout_session s ON s.id = es.session_id " +
                "WHERE s.client_id = ?",
                Number.class, uidBytes
            );
            totalVolumeKg = allVol == null ? 0L : allVol.longValue();
        } catch (DataAccessException ignored) { }

        int daysElapsed = Math.max(1, LocalDate.now(IST).getDayOfMonth());
        int attendancePct = (int) Math.min(100, Math.round((monthAttendanceDays * 100.0) / daysElapsed));

        int totalEx = (int) workoutMap.get("totalExercises");
        int compEx = (int) workoutMap.get("completedExercises");
        int goalPercent = totalEx > 0
            ? (int) Math.min(100, Math.round((compEx * 100.0) / totalEx))
            : (todaySets > 0 ? 100 : 0);

        List<BodyMeasurement> allMeas = measurements.findByClientIdOrderByMeasuredAtDesc(userId);
        List<BodyMeasurement> weightEntries = allMeas.stream().filter(m -> m.getWeightKg() != null).toList();
        BigDecimal currentWeight = weightEntries.isEmpty() ? null : weightEntries.get(0).getWeightKg();
        BigDecimal startingWeight = weightEntries.isEmpty() ? null : weightEntries.get(weightEntries.size() - 1).getWeightKg();
        BigDecimal weightDelta = (currentWeight != null && startingWeight != null)
            ? currentWeight.subtract(startingWeight)
            : null;

        List<BodyMeasurement> chrono = new ArrayList<>(weightEntries);
        Collections.reverse(chrono);
        if (chrono.size() > 10) {
            chrono = chrono.subList(chrono.size() - 10, chrono.size());
        }
        DateTimeFormatter fmt = SHORT_DATE.withZone(IST);
        List<Map<String, Object>> weightHistory = new ArrayList<>();
        for (BodyMeasurement bm : chrono) {
            weightHistory.add(Map.of(
                "id", bm.getId().toString(),
                "weightKg", bm.getWeightKg(),
                "dateLabel", fmt.format(bm.getMeasuredAt())
            ));
        }

        List<BodyMeasurement> bodyMeasEntries = allMeas.stream().filter(ClientApiController::hasBodyMeasurements).toList();

        List<ClientAsset> photos = assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(userId, ClientAsset.AssetType.PROGRESS_PHOTO);
        List<ClientAsset> reports = assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(userId, ClientAsset.AssetType.HEALTH_REPORT);

        Map<String, Object> map = new HashMap<>();
        map.put("goalPercent", goalPercent);
        map.put("todayVolumeKg", todayVolumeKg);
        map.put("todaySets", todaySets);
        map.put("streakDays", streakDays);
        map.put("currentWeightKg", currentWeight);
        map.put("weightDeltaKg", weightDelta);
        map.put("weightHistory", weightHistory);
        map.put("totalSessions", totalSessions);
        map.put("totalVolumeKg", totalVolumeKg);
        map.put("measurementCount", bodyMeasEntries.size());
        map.put("lastMeasurementLabel", bodyMeasEntries.isEmpty() ? "None yet" : fmt.format(bodyMeasEntries.get(0).getMeasuredAt()));
        map.put("photoCount", photos.size());
        map.put("reportCount", reports.size());
        map.put("lastReportLabel", reports.isEmpty() ? "None yet" : fmt.format(reports.get(0).getCreatedAt()));
        map.put("monthAttendanceDays", monthAttendanceDays);
        map.put("daysElapsedInMonth", daysElapsed);
        map.put("attendancePct", attendancePct);
        return map;
    }

    private List<Map<String, Object>> fetchWeeklySchedule(byte[] uidBytes) {
        try {
            return jdbc.queryForList(
                "SELECT BIN_TO_UUID(ws.id) AS scheduleId, " +
                "COALESCE(wp.title, 'Assigned Workout') AS planTitle, " +
                "DATE_FORMAT(ws.scheduled_at, '%a, %b %e') AS dateLabel, " +
                "TRIM(DATE_FORMAT(ws.scheduled_at, '%l:%i %p')) AS timeLabel, " +
                "COALESCE(ws.duration_min, 45) AS durationMin, " +
                "ws.status, COALESCE(ws.client_note, '') AS clientNote, " +
                "(DATE(ws.scheduled_at) = CURDATE()) AS isToday, " +
                "(DATE(ws.scheduled_at) > CURDATE()) AS isFuture " +
                "FROM workout_schedule ws LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                "WHERE ws.client_id = ? AND (YEARWEEK(ws.scheduled_at, 1) = YEARWEEK(CURDATE(), 1) " +
                "OR (ws.scheduled_at >= CURDATE() AND ws.scheduled_at < DATE_ADD(CURDATE(), INTERVAL 14 DAY))) " +
                "ORDER BY ws.scheduled_at",
                uidBytes
            );
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    private List<Map<String, Object>> fetchWorkoutHistory(byte[] uidBytes) {
        try {
            List<Map<String, Object>> sessions = jdbc.queryForList(
                "SELECT BIN_TO_UUID(s.id) AS sessionId, " +
                "COALESCE(wp.title, 'Workout Session') AS title, " +
                "DATE_FORMAT(s.started_at, '%d %b, %Y') AS dateLabel, " +
                "COUNT(DISTINCT es.exercise_id) AS exerciseCount, " +
                "COUNT(es.id) AS totalSets, " +
                "COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) AS totalVolumeKg " +
                "FROM workout_session s " +
                "LEFT JOIN workout_plan wp ON wp.id = s.plan_id " +
                "LEFT JOIN exercise_set es ON es.session_id = s.id " +
                "WHERE s.client_id = ? " +
                "GROUP BY s.id, wp.title, s.started_at " +
                "ORDER BY s.started_at DESC LIMIT 20",
                uidBytes
            );
            for (Map<String, Object> session : sessions) {
                byte[] sidBytes = parseUuidBytes(String.valueOf(session.get("sessionId")));
                if (sidBytes != null) {
                    List<Map<String, Object>> exDetails = jdbc.queryForList(
                        "SELECT e.name, COUNT(*) AS sets, MAX(es.reps) AS reps, MAX(es.weight_kg) AS weightKg " +
                        "FROM exercise_set es JOIN exercise e ON e.id = es.exercise_id " +
                        "WHERE es.session_id = ? GROUP BY e.id, e.name ORDER BY MIN(es.recorded_at)",
                        sidBytes
                    );
                    session.put("exercises", exDetails);
                } else {
                    session.put("exercises", Collections.emptyList());
                }
            }
            return sessions;
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    private static boolean hasBodyMeasurements(BodyMeasurement bm) {
        return bm.getChestCm() != null
            || bm.getWaistCm() != null
            || bm.getArmsCm() != null
            || bm.getHipsCm() != null
            || bm.getThighsCm() != null;
    }

    private List<Map<String, Object>> fetchMeasurements(UUID userId) {
        DateTimeFormatter fmt = SHORT_DATE.withZone(IST);
        List<Map<String, Object>> list = new ArrayList<>();
        for (BodyMeasurement bm : measurements.findByClientIdOrderByMeasuredAtDesc(userId)) {
            if (!hasBodyMeasurements(bm)) {
                continue;
            }
            Map<String, Object> m = new HashMap<>();
            m.put("id", bm.getId().toString());
            m.put("weightKg", bm.getWeightKg());
            m.put("armsCm", bm.getArmsCm());
            m.put("chestCm", bm.getChestCm());
            m.put("waistCm", bm.getWaistCm());
            m.put("hipsCm", bm.getHipsCm());
            m.put("thighsCm", bm.getThighsCm());
            m.put("dateLabel", fmt.format(bm.getMeasuredAt()));
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> fetchAssets(UUID userId, ClientAsset.AssetType type) {
        DateTimeFormatter fmt = SHORT_DATE.withZone(IST);
        List<Map<String, Object>> list = new ArrayList<>();
        for (ClientAsset asset : assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(userId, type)) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", asset.getId().toString());
            m.put("label", asset.getDescription() != null ? asset.getDescription() : asset.getOriginalName());
            m.put("fileName", asset.getOriginalName());
            m.put("dateLabel", fmt.format(asset.getCreatedAt()));
            m.put("downloadUrl", "/client/assets/" + asset.getId() + "/download");
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> fetchNotifications(byte[] uidBytes) {
        try {
            return jdbc.queryForList(
                "SELECT BIN_TO_UUID(id) AS id, kind, title, body, " +
                "COALESCE(target_url, '') AS targetUrl, (read_at IS NOT NULL) AS isRead, " +
                "DATE_FORMAT(created_at, '%d %b, %l:%i %p') AS createdAtLabel " +
                "FROM app_notification WHERE user_id = ? ORDER BY created_at DESC LIMIT 15",
                uidBytes
            );
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    private Map<String, Object> fetchClientProfile(User user, byte[] uidBytes) {
        Map<String, Object> map = new HashMap<>();
        map.put("dob", "");
        map.put("whatsappNumber", "");
        map.put("houseNo", "");
        map.put("buildingName", "");
        map.put("street", "");
        map.put("area", "");
        map.put("city", "");
        map.put("heightCm", null);
        map.put("sex", "");
        map.put("goals", "");
        map.put("medicalNotes", "");
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT date_of_birth, whatsapp_number, house_no, building_name, street, area, city, " +
                "height_cm, sex, goals, medical_notes FROM client_profile WHERE user_id = ? LIMIT 1",
                uidBytes
            );
            if (!rows.isEmpty()) {
                Map<String, Object> r = rows.get(0);
                map.put("dob", r.get("date_of_birth") != null ? String.valueOf(r.get("date_of_birth")) : "");
                map.put("whatsappNumber", r.get("whatsapp_number") != null ? String.valueOf(r.get("whatsapp_number")) : "");
                map.put("houseNo", r.get("house_no") != null ? String.valueOf(r.get("house_no")) : "");
                map.put("buildingName", r.get("building_name") != null ? String.valueOf(r.get("building_name")) : "");
                map.put("street", r.get("street") != null ? String.valueOf(r.get("street")) : "");
                map.put("area", r.get("area") != null ? String.valueOf(r.get("area")) : "");
                map.put("city", r.get("city") != null ? String.valueOf(r.get("city")) : "");
                map.put("heightCm", r.get("height_cm"));
                map.put("sex", r.get("sex") != null ? String.valueOf(r.get("sex")) : "");
                map.put("goals", r.get("goals") != null ? String.valueOf(r.get("goals")) : "");
                map.put("medicalNotes", r.get("medical_notes") != null ? String.valueOf(r.get("medical_notes")) : "");
            }
        } catch (DataAccessException ignored) { }
        return map;
    }

    private static String trimTo(Object raw, int maxLen) {
        if (raw == null) return null;
        String trimmed = String.valueOf(raw).trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private static String normalizePhone(Object raw) {
        if (raw == null) return null;
        String cleaned = String.valueOf(raw).replaceAll("[\\s()-]+", "").trim();
        if (cleaned.isEmpty()) return null;
        if (cleaned.matches("^[0-9]{10}$")) {
            return "+91" + cleaned;
        }
        if (cleaned.matches("^\\+[1-9][0-9]{7,14}$")) {
            return cleaned;
        }
        return null;
    }

    private static boolean allNullOrPositive(BigDecimal... values) {
        for (BigDecimal v : values) {
            if (v != null && v.compareTo(BigDecimal.ZERO) <= 0) return false;
        }
        return true;
    }

    private static int parseTargetRepsInt(String raw) {
        if (raw == null || raw.isBlank()) return 10;
        String[] nums = raw.replaceAll("[^0-9]+", " ").trim().split("\\s+");
        if (nums.length == 0 || nums[0].isEmpty()) return 10;
        try {
            int first = Integer.parseInt(nums[0]);
            if (nums.length > 1) {
                int second = Integer.parseInt(nums[1]);
                return Math.max(1, Math.min(1000, (first + second) / 2));
            }
            return Math.max(1, Math.min(1000, first));
        } catch (NumberFormatException ex) {
            return 10;
        }
    }

    private static BigDecimal parseDecimal(Object val) {
        if (val == null || String.valueOf(val).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(val)); } catch (Exception ex) { return null; }
    }

    private static ZoneId resolveZone(String tz) {
        try { return (tz != null && !tz.isBlank()) ? ZoneId.of(tz) : IST; }
        catch (Exception ex) { return IST; }
    }

    private static String greetingFor(LocalTime time) {
        int h = time.getHour();
        if (h < 12) return "Good morning";
        if (h < 17) return "Good afternoon";
        return "Good evening";
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "Member";
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "AF";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private static byte[] parseUuidBytes(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try { return toBytes(UUID.fromString(raw.trim())); } catch (IllegalArgumentException ex) { return null; }
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer buf = ByteBuffer.wrap(new byte[16]);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return buf.array();
    }
}
