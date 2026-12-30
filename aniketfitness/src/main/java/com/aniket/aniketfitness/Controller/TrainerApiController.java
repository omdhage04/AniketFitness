package com.aniket.aniketfitness.Controller;

import com.aniket.aniketfitness.Service.FileCompressionService;
import com.aniket.aniketfitness.Service.MembershipStatusService;
import com.aniket.aniketfitness.Service.TrainerQueryService;
import com.aniket.aniketfitness.Service.VideoService;
import com.aniket.aniketfitness.Service.WebPushService;
import com.aniket.aniketfitness.util.FileSecurityUtil;
import com.aniket.aniketfitness.model.BodyMeasurement;
import com.aniket.aniketfitness.model.ClientAsset;
import com.aniket.aniketfitness.model.Membership;
import com.aniket.aniketfitness.model.TrainingVideo;
import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.BodyMeasurementRepository;
import com.aniket.aniketfitness.repository.ClientAssetRepository;
import com.aniket.aniketfitness.repository.MembershipRepository;
import com.aniket.aniketfitness.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** JSON REST API serving session-isolated data and management actions for the Trainer/Admin dashboard. */
@RestController
@RequestMapping("/api/trainer")
public class TrainerApiController {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_HEADER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    private static final Path AVATAR_ROOT = Paths.get("uploads", "avatars");
    private static final Path EXERCISE_ROOT = Paths.get("uploads", "exercises");

    private final UserRepository users;
    private final MembershipRepository memberships;
    private final BodyMeasurementRepository measurements;
    private final ClientAssetRepository assets;
    private final VideoService videoService;
    private final TrainerQueryService queryService;
    private final FileCompressionService compressionService;
    private final WebPushService webPushService;
    private final JdbcTemplate jdbc;

    public TrainerApiController(
        UserRepository users,
        MembershipRepository memberships,
        BodyMeasurementRepository measurements,
        ClientAssetRepository assets,
        VideoService videoService,
        TrainerQueryService queryService,
        FileCompressionService compressionService,
        WebPushService webPushService,
        JdbcTemplate jdbc
    ) {
        this.users = users;
        this.memberships = memberships;
        this.measurements = measurements;
        this.assets = assets;
        this.videoService = videoService;
        this.queryService = queryService;
        this.compressionService = compressionService;
        this.webPushService = webPushService;
        this.jdbc = jdbc;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard(HttpServletRequest request) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Trainer authorization required"));
        }

        UUID staffId = staff.getId();
        byte[] staffBytes = toBytes(staffId);
        ZoneId zone = resolveZone(staff.getTimezone());
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate today = now.toLocalDate();

        HttpSession session = request.getSession(false);
        Object picObj = session == null ? null : session.getAttribute("loggedInUserPicture");
        String oauthAvatar = picObj instanceof String s && !s.isBlank() ? s : null;
        String customAvatar = TrainerQueryService.resolveAvatarUrl(staffId);
        String avatarUrl = customAvatar != null ? customAvatar : oauthAvatar;

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", staffId.toString());
        userMap.put("fullName", staff.getFullName() != null ? staff.getFullName() : "Coach");
        userMap.put("firstName", firstName(staff.getFullName()));
        userMap.put("email", staff.getEmail() != null ? staff.getEmail() : "");
        userMap.put("initials", initials(staff.getFullName()));
        userMap.put("avatarUrl", avatarUrl);
        userMap.put("role", staff.getRole().name());
        userMap.put("staffCode", "TR-" + staffId.toString().substring(0, 4).toUpperCase(Locale.ROOT));

        Map<String, Object> todayMap = new HashMap<>();
        todayMap.put("dateLabel", DATE_HEADER.format(today));
        todayMap.put("greeting", greetingFor(now.toLocalTime()));

        List<Map<String, Object>> clients = queryService.fetchClients(staffBytes, today);
        List<Map<String, Object>> exercises = queryService.fetchExercises();
        List<Map<String, Object>> plans = queryService.fetchPlans(staff, staffBytes);
        List<Map<String, Object>> schedule = queryService.fetchSchedule(staff, staffBytes);
        List<Map<String, Object>> recentSessions = queryService.fetchRecentSessions(staff, staffBytes);
        List<Map<String, Object>> videos = queryService.fetchTrainerVideos(staffId);

        long assignedCount = clients.stream().filter(c -> Boolean.TRUE.equals(c.get("assigned"))).count();
        long activeMembershipCount = clients.stream().filter(c -> Boolean.TRUE.equals(c.get("membershipActive"))).count();
        long todaySessionCount = schedule.stream().filter(s -> isTrue(s.get("isToday"))).count();
        long completedTodayCount = schedule.stream()
            .filter(s -> isTrue(s.get("isToday")) && "PRESENT".equals(s.get("status")))
            .count();

        long delayedPaymentCount = clients.stream().filter(c -> Boolean.TRUE.equals(c.get("delayedPayment"))).count();
        long gracePeriodCount = clients.stream().filter(c -> Boolean.TRUE.equals(c.get("inGracePeriod"))).count();
        TreeSet<String> categorySet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Map<String, Object> p : plans) {
            Object cat = p.get("category");
            if (cat != null && !String.valueOf(cat).isBlank()) categorySet.add(String.valueOf(cat).trim());
        }
        for (Map<String, Object> e : exercises) {
            Object cat = e.get("category");
            if (cat != null && !String.valueOf(cat).isBlank()) categorySet.add(String.valueOf(cat).trim());
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalClients", clients.size());
        stats.put("assignedClients", assignedCount);
        stats.put("activeMemberships", activeMembershipCount);
        stats.put("delayedPayments", delayedPaymentCount);
        stats.put("gracePeriodClients", gracePeriodCount);
        stats.put("todaySessions", todaySessionCount);
        stats.put("completedToday", completedTodayCount);
        stats.put("totalPlans", plans.size());
        stats.put("totalExercises", exercises.size());
        stats.put("totalVideos", videos.size());

        Map<String, Object> response = new HashMap<>();
        response.put("user", userMap);
        response.put("today", todayMap);
        response.put("stats", stats);
        response.put("clients", clients);
        response.put("exercises", exercises);
        response.put("plans", plans);
        response.put("workoutCategories", new ArrayList<>(categorySet));
        response.put("schedule", schedule);
        response.put("recentSessions", recentSessions);
        response.put("videos", videos);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/clients/{clientId}")
    public ResponseEntity<Map<String, Object>> getClientDetail(
        @PathVariable UUID clientId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        User client = users.findById(clientId).orElse(null);
        if (client == null || client.getRole() != User.Role.CLIENT) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Client not found."));
        }

        byte[] cidBytes = toBytes(clientId);
        LocalDate today = LocalDate.now(IST);
        DateTimeFormatter fmt = SHORT_DATE.withZone(IST);

        Map<String, Object> profile = new HashMap<>();
        profile.put("id", client.getId().toString());
        profile.put("fullName", client.getFullName());
        profile.put("email", client.getEmail());
        profile.put("phone", client.getPhone() != null ? client.getPhone() : "");
        profile.put("age", client.getAge());
        profile.put("memberCode", "AF-" + client.getId().toString().substring(0, 4).toUpperCase(Locale.ROOT));

        try {
            List<Map<String, Object>> profRows = jdbc.queryForList(
                "SELECT date_of_birth, whatsapp_number, house_no, building_name, street, area, city, " +
                "height_cm, sex, goals, medical_notes FROM client_profile WHERE user_id = ? LIMIT 1",
                cidBytes
            );
            if (!profRows.isEmpty()) {
                Map<String, Object> r = profRows.get(0);
                profile.put("dob", r.get("date_of_birth") != null ? String.valueOf(r.get("date_of_birth")) : "");
                profile.put("whatsappNumber", r.get("whatsapp_number") != null ? String.valueOf(r.get("whatsapp_number")) : "");
                profile.put("houseNo", r.get("house_no") != null ? String.valueOf(r.get("house_no")) : "");
                profile.put("buildingName", r.get("building_name") != null ? String.valueOf(r.get("building_name")) : "");
                profile.put("street", r.get("street") != null ? String.valueOf(r.get("street")) : "");
                profile.put("area", r.get("area") != null ? String.valueOf(r.get("area")) : "");
                profile.put("city", r.get("city") != null ? String.valueOf(r.get("city")) : "");
                profile.put("heightCm", r.get("height_cm"));
                profile.put("sex", r.get("sex"));
                profile.put("goals", r.get("goals"));
                profile.put("medicalNotes", r.get("medical_notes"));
            }
        } catch (DataAccessException ignored) { }

        Membership m = memberships.findTopByClientIdOrderByEndDateDesc(clientId).orElse(null);
        Map<String, Object> membershipMap = MembershipStatusService.evaluate(m, today).toTrainerDetailMap();

        List<BodyMeasurement> allMeas = measurements.findByClientIdOrderByMeasuredAtDesc(clientId);
        List<Map<String, Object>> measList = new ArrayList<>();
        for (BodyMeasurement bm : allMeas) {
            if (bm.getChestCm() == null && bm.getWaistCm() == null && bm.getArmsCm() == null
                && bm.getHipsCm() == null && bm.getThighsCm() == null) {
                continue;
            }
            Map<String, Object> row = new HashMap<>();
            row.put("id", bm.getId().toString());
            row.put("weightKg", bm.getWeightKg());
            row.put("chestCm", bm.getChestCm());
            row.put("waistCm", bm.getWaistCm());
            row.put("armsCm", bm.getArmsCm());
            row.put("hipsCm", bm.getHipsCm());
            row.put("thighsCm", bm.getThighsCm());
            row.put("notes", bm.getNotes() != null ? bm.getNotes() : "");
            row.put("dateLabel", FULL_DATE.withZone(IST).format(bm.getMeasuredAt()));
            measList.add(row);
        }

        List<BodyMeasurement> weightEntries = allMeas.stream().filter(bm -> bm.getWeightKg() != null).toList();
        BigDecimal currentWeight = weightEntries.isEmpty() ? null : weightEntries.get(0).getWeightKg();
        BigDecimal startingWeight = weightEntries.isEmpty() ? null : weightEntries.get(weightEntries.size() - 1).getWeightKg();
        BigDecimal weightDelta = (currentWeight != null && startingWeight != null)
            ? currentWeight.subtract(startingWeight) : null;

        List<BodyMeasurement> chrono = new ArrayList<>(weightEntries);
        Collections.reverse(chrono);
        if (chrono.size() > 8) chrono = chrono.subList(chrono.size() - 8, chrono.size());
        List<Map<String, Object>> weightHistory = new ArrayList<>();
        for (BodyMeasurement bm : chrono) {
            weightHistory.add(Map.of(
                "id", bm.getId().toString(),
                "weightKg", bm.getWeightKg(),
                "dateLabel", fmt.format(bm.getMeasuredAt())
            ));
        }

        int totalSessions = 0;
        long totalVolumeKg = 0L;
        int monthAttendanceDays = 0;
        try {
            Number sessCnt = jdbc.queryForObject("SELECT COUNT(*) FROM workout_session WHERE client_id = ?", Number.class, cidBytes);
            totalSessions = sessCnt == null ? 0 : sessCnt.intValue();
            Number vol = jdbc.queryForObject(
                "SELECT COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) FROM exercise_set es " +
                "JOIN workout_session s ON s.id = es.session_id WHERE s.client_id = ?",
                Number.class, cidBytes
            );
            totalVolumeKg = vol == null ? 0L : vol.longValue();
            Number monthAtt = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT DATE(started_at)) FROM workout_session " +
                "WHERE client_id = ? AND YEAR(started_at) = YEAR(CURDATE()) AND MONTH(started_at) = MONTH(CURDATE())",
                Number.class, cidBytes
            );
            monthAttendanceDays = monthAtt == null ? 0 : monthAtt.intValue();
        } catch (DataAccessException ignored) { }

        int daysElapsed = Math.max(1, today.getDayOfMonth());
        int attendancePct = (int) Math.min(100, Math.round((monthAttendanceDays * 100.0) / daysElapsed));

        Map<String, Object> analyticsMap = new HashMap<>();
        analyticsMap.put("totalSessions", totalSessions);
        analyticsMap.put("totalVolumeKg", totalVolumeKg);
        analyticsMap.put("monthAttendanceDays", monthAttendanceDays);
        analyticsMap.put("daysElapsedInMonth", daysElapsed);
        analyticsMap.put("attendancePct", attendancePct);
        analyticsMap.put("currentWeightKg", currentWeight);
        analyticsMap.put("weightDeltaKg", weightDelta);
        analyticsMap.put("weightHistory", weightHistory);

        List<Map<String, Object>> sessions = Collections.emptyList();
        try {
            sessions = jdbc.queryForList(
                "SELECT BIN_TO_UUID(s.id) AS sessionId, COALESCE(wp.title, 'Workout Session') AS title, " +
                "DATE_FORMAT(s.started_at, '%d %b, %Y') AS dateLabel, " +
                "COUNT(DISTINCT es.exercise_id) AS exerciseCount, COUNT(es.id) AS totalSets, " +
                "COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) AS totalVolumeKg " +
                "FROM workout_session s LEFT JOIN workout_plan wp ON wp.id = s.plan_id " +
                "LEFT JOIN exercise_set es ON es.session_id = s.id " +
                "WHERE s.client_id = ? GROUP BY s.id, wp.title, s.started_at ORDER BY s.started_at DESC LIMIT 12",
                cidBytes
            );
        } catch (DataAccessException ignored) { }

        List<Map<String, Object>> photos = new ArrayList<>();
        for (ClientAsset a : assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(clientId, ClientAsset.AssetType.PROGRESS_PHOTO)) {
            photos.add(Map.of(
                "id", a.getId().toString(),
                "label", a.getDescription() != null ? a.getDescription() : a.getOriginalName(),
                "dateLabel", FULL_DATE.withZone(IST).format(a.getCreatedAt()),
                "downloadUrl", "/api/trainer/clients/" + clientId + "/assets/" + a.getId() + "/download"
            ));
        }

        List<Map<String, Object>> reports = new ArrayList<>();
        for (ClientAsset a : assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(clientId, ClientAsset.AssetType.HEALTH_REPORT)) {
            reports.add(Map.of(
                "id", a.getId().toString(),
                "label", a.getDescription() != null ? a.getDescription() : a.getOriginalName(),
                "fileName", a.getOriginalName() != null ? a.getOriginalName() : "report",
                "dateLabel", FULL_DATE.withZone(IST).format(a.getCreatedAt()),
                "downloadUrl", "/api/trainer/clients/" + clientId + "/assets/" + a.getId() + "/download"
            ));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("profile", profile);
        result.put("membership", membershipMap);
        result.put("analytics", analyticsMap);
        result.put("measurements", measList);
        result.put("sessions", sessions);
        result.put("photos", photos);
        result.put("reports", reports);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/clients/{clientId}/assets/{assetId}/download")
    public ResponseEntity<Resource> downloadClientAsset(
        @PathVariable UUID clientId,
        @PathVariable UUID assetId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ClientAsset asset = assets.findByIdAndClientId(assetId, clientId).orElse(null);
        if (asset == null) return ResponseEntity.notFound().build();
        Path uploadRoot = Paths.get("uploads", "client-assets");
        Path path;
        try {
            path = FileSecurityUtil.resolveContainedPath(uploadRoot, Paths.get(asset.getObjectKey()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (!Files.exists(path)) return ResponseEntity.notFound().build();
        String safeMime = asset.getMimeType() != null ? asset.getMimeType().toLowerCase(Locale.ROOT) : "";
        boolean safeInline = safeMime.equals("application/pdf") || safeMime.equals("image/jpeg")
            || safeMime.equals("image/png") || safeMime.equals("image/webp") || safeMime.equals("image/gif");
        MediaType type = MediaType.APPLICATION_OCTET_STREAM;
        if (safeInline) {
            try { type = MediaType.parseMediaType(safeMime); } catch (Exception ignored) { }
        }
        String safeFile = (asset.getOriginalName() == null ? "file" : asset.getOriginalName())
            .replaceAll("[^a-zA-Z0-9._-]", "_");
        return ResponseEntity.ok()
            .contentType(type)
            .header(HttpHeaders.CONTENT_DISPOSITION, (safeInline ? "inline" : "attachment") + "; filename=\"" + safeFile + "\"")
            .body(new FileSystemResource(path));
    }

    @PostMapping("/clients/{clientId}/assign")
    public ResponseEntity<Map<String, Object>> assignClient(
        @PathVariable UUID clientId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        User client = users.findById(clientId).orElse(null);
        if (client == null || client.getRole() != User.Role.CLIENT) {
            return ResponseEntity.badRequest().body(Map.of("message", "Client account not found."));
        }
        try {
            jdbc.update(
                "INSERT INTO trainer_client (trainer_id, client_id, status, started_at) VALUES (?, ?, 'ACTIVE', CURDATE()) " +
                "ON DUPLICATE KEY UPDATE status = 'ACTIVE', ended_at = NULL",
                toBytes(staff.getId()), toBytes(clientId)
            );
            return ResponseEntity.ok(Map.of("message", client.getFullName() + " assigned to you."));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not assign client."));
        }
    }

    @PostMapping("/clients/{clientId}/membership")
    public ResponseEntity<Map<String, Object>> updateMembership(
        @PathVariable UUID clientId,
        @RequestBody(required = false) Map<String, Object> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        User client = users.findById(clientId).orElse(null);
        if (client == null || client.getRole() != User.Role.CLIENT) {
            return ResponseEntity.badRequest().body(Map.of("message", "Client account not found."));
        }

        String action = body != null && body.get("action") != null
            ? String.valueOf(body.get("action")).trim().toUpperCase(Locale.ROOT)
            : "ACTIVATE";
        LocalDate today = LocalDate.now(IST);

        if ("DEACTIVATE".equals(action)) {
            Membership current = memberships.findTopByClientIdOrderByEndDateDesc(clientId).orElse(null);
            if (current != null) {
                current.setStatus(Membership.Status.INACTIVE);
                current.setDelayDays(0);
                current.setDelayPaymentUntil(null);
                current.setDelayNote(null);
                current.setDelayedAt(null);
                memberships.save(current);
            }
            return ResponseEntity.ok(Map.of("message", "Membership deactivated for " + client.getFullName()));
        }

        if ("DELAY_PAYMENT".equals(action)) {
            int delayDays;
            try {
                delayDays = body != null && body.get("days") != null
                    ? Integer.parseInt(String.valueOf(body.get("days")).trim())
                    : 0;
            } catch (NumberFormatException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid number of days to extend."));
            }
            if (delayDays < 1 || delayDays > 365) {
                return ResponseEntity.badRequest().body(Map.of("message", "Extension days must be between 1 and 365."));
            }
            String delayNote = body != null && body.get("note") != null
                ? String.valueOf(body.get("note")).trim()
                : "";
            if (delayNote.length() > 255) {
                delayNote = delayNote.substring(0, 255);
            }

            Membership m = memberships.findTopByClientIdOrderByEndDateDesc(clientId).orElse(new Membership());
            m.setClientId(clientId);
            if (m.getPlanName() == null || m.getPlanName().isBlank()) {
                m.setPlanName("Monthly Membership");
            }
            if (m.getStartDate() == null) {
                m.setStartDate(today);
            }
            if (m.getEndDate() == null) {
                m.setEndDate(today);
            }
            LocalDate currentEffectiveEnd = (m.getDelayPaymentUntil() != null && m.getDelayPaymentUntil().isAfter(m.getEndDate()))
                ? m.getDelayPaymentUntil()
                : m.getEndDate();
            LocalDate baseDate = currentEffectiveEnd.isAfter(today) ? currentEffectiveEnd : today;
            LocalDate extendedUntil = baseDate.plusDays(delayDays);

            m.setStatus(Membership.Status.ACTIVE);
            m.setDelayDays(m.getDelayDays() + delayDays);
            m.setDelayPaymentUntil(extendedUntil);
            m.setDelayedAt(today);
            if (!delayNote.isEmpty()) {
                m.setDelayNote(delayNote);
            }
            memberships.save(m);

            String pushTitle = "Delay Payment Extension (" + delayDays + " day" + (delayDays == 1 ? "" : "s") + ")";
            String pushBody = "Your membership was extended under Delay Payment until "
                + FULL_DATE.format(extendedUntil)
                + (delayNote.isEmpty() ? "" : " — " + delayNote)
                + ". Please complete payment.";
            try {
                jdbc.update(
                    "INSERT INTO app_notification (id, user_id, kind, title, body, target_url) VALUES (?, ?, 'SYSTEM', ?, ?, ?)",
                    toBytes(UUID.randomUUID()),
                    toBytes(clientId),
                    pushTitle,
                    pushBody,
                    "/client/profile"
                );
                webPushService.sendToUser(clientId, pushTitle, pushBody, "/client/profile");
            } catch (DataAccessException ignored) { }

            return ResponseEntity.ok(Map.of(
                "message", "Delay Payment extended by " + delayDays + " day" + (delayDays == 1 ? "" : "s")
                    + " for " + client.getFullName() + " (until " + FULL_DATE.format(extendedUntil) + ")",
                "delayUntil", FULL_DATE.format(extendedUntil),
                "delayDays", m.getDelayDays()
            ));
        }

        int days = 30;
        if (body != null && body.get("days") != null) {
            try {
                days = Math.max(1, Math.min(365, Integer.parseInt(String.valueOf(body.get("days")))));
            } catch (NumberFormatException ignored) { }
        }
        String planName = body != null && body.get("planName") != null && !String.valueOf(body.get("planName")).isBlank()
            ? String.valueOf(body.get("planName")).trim()
            : "Monthly Membership";

        Membership m = memberships.findTopByClientIdOrderByEndDateDesc(clientId).orElse(new Membership());
        m.setClientId(clientId);
        m.setPlanName(planName);
        boolean currentlyActive = m.getStatus() == Membership.Status.ACTIVE
            && m.getEndDate() != null
            && !m.getEndDate().plusDays(MembershipStatusService.GRACE_DAYS).isBefore(today);
        LocalDate start = currentlyActive && m.getEndDate().isAfter(today)
            ? m.getStartDate()
            : today;
        LocalDate end = currentlyActive && m.getEndDate().isAfter(today)
            ? m.getEndDate().plusDays(days)
            : today.plusDays(days);
        m.setStartDate(start);
        m.setEndDate(end);
        m.setLastPaidAt(today);
        m.setStatus(Membership.Status.ACTIVE);
        // Normal renewal/activation clears any previous Delay Payment state
        m.setDelayDays(0);
        m.setDelayPaymentUntil(null);
        m.setDelayNote(null);
        m.setDelayedAt(null);
        memberships.save(m);

        try {
            jdbc.update(
                "INSERT INTO app_notification (id, user_id, kind, title, body, target_url) VALUES (?, ?, 'SYSTEM', ?, ?, ?)",
                toBytes(UUID.randomUUID()),
                toBytes(clientId),
                "Membership Activated",
                planName + " active until " + FULL_DATE.format(end)
                    + " (+" + MembershipStatusService.GRACE_DAYS + " overdue grace days)",
                "/client/profile"
            );
        } catch (DataAccessException ignored) { }

        return ResponseEntity.ok(Map.of("message", planName + " activated for " + client.getFullName()));
    }

    @PostMapping("/exercises")
    @Transactional
    public ResponseEntity<Map<String, Object>> createExercise(
        @RequestBody Map<String, String> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        String name = body != null && body.get("name") != null ? body.get("name").trim() : "";
        String muscleGroup = body != null && body.get("muscleGroup") != null ? body.get("muscleGroup").trim() : "";
        String equipment = body != null && body.get("equipment") != null ? body.get("equipment").trim() : "";
        if (name.length() < 2 || name.length() > 120) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a valid exercise name."));
        }
        if (muscleGroup.isEmpty() || muscleGroup.length() > 60) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select or enter a muscle group."));
        }
        try {
            UUID id = UUID.randomUUID();
            byte[] exBytes = toBytes(id);
            byte[] staffBytes = toBytes(staff.getId());
            jdbc.update(
                "INSERT INTO exercise (id, name, muscle_group, equipment, is_active, created_by) VALUES (?, ?, ?, ?, TRUE, ?)",
                exBytes, name, muscleGroup, equipment.isEmpty() ? null : equipment, staffBytes
            );

            // Also create a matching ready-to-schedule workout plan categorized by equipment + muscle group
            String category = body != null && body.get("category") != null && !body.get("category").trim().isEmpty()
                ? body.get("category").trim()
                : MembershipStatusService.buildWorkoutCategory(equipment, muscleGroup);
            if (category.length() > 80) category = category.substring(0, 80);

            UUID planId = UUID.randomUUID();
            byte[] planBytes = toBytes(planId);
            jdbc.update(
                "INSERT INTO workout_plan (id, trainer_id, client_id, title, category, notes, is_template, is_active) VALUES (?, ?, NULL, ?, ?, ?, TRUE, TRUE)",
                planBytes, staffBytes, name, category, muscleGroup + (equipment.isEmpty() ? "" : " · " + equipment)
            );
            jdbc.update(
                "INSERT INTO workout_plan_exercise (id, plan_id, exercise_id, sort_order, target_sets, target_reps, rest_seconds) " +
                "VALUES (?, ?, ?, 1, 3, '8-12', 90)",
                toBytes(UUID.randomUUID()), planBytes, exBytes
            );

            return ResponseEntity.ok(Map.of(
                "message", "Exercise added & categorized as " + category + ": " + name,
                "id", id.toString(),
                "planId", planId.toString(),
                "category", category
            ));
        } catch (DataAccessException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exercise already exists in that muscle group."));
        }
    }

    @PostMapping("/avatar")
    public ResponseEntity<Map<String, Object>> uploadStaffAvatar(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        try {
            String validationError = FileSecurityUtil.validateUpload(file, false);
            if (validationError != null) {
                return ResponseEntity.badRequest().body(Map.of("message", validationError));
            }
            Path dir = FileSecurityUtil.resolveContainedPath(AVATAR_ROOT, AVATAR_ROOT.resolve(staff.getId().toString()));
            Files.createDirectories(dir);
            String rawName = (file.getOriginalFilename() == null ? "avatar.jpg" : file.getOriginalFilename())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
            String rawMime = file.getContentType() != null ? file.getContentType() : "image/jpeg";
            FileCompressionService.CompressedFile compressed =
                compressionService.compress(file.getBytes(), rawName, rawMime);
            String ext = compressed.mimeType().contains("png") ? ".png"
                : compressed.mimeType().contains("webp") ? ".webp" : ".jpg";
            try (var stream = Files.list(dir)) {
                stream.forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) { }
                });
            }
            Path target = FileSecurityUtil.resolveContainedPath(dir, dir.resolve("avatar" + ext));
            Files.write(target, compressed.bytes());
            return ResponseEntity.ok(Map.of(
                "message", "Profile photo updated.",
                "avatarUrl", "/api/client/coach-avatar/" + staff.getId() + "?v=" + System.currentTimeMillis()
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Could not save profile photo."));
        }
    }

    @PostMapping("/exercises/{exerciseId}/photo")
    public ResponseEntity<Map<String, Object>> uploadExercisePhoto(
        @PathVariable UUID exerciseId,
        @RequestParam("file") MultipartFile file,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        try {
            Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM exercise WHERE id = ? AND is_active = TRUE",
                Integer.class,
                toBytes(exerciseId)
            );
            if (exists == null || exists == 0) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Exercise not found."));
            }
            String validationError = FileSecurityUtil.validateUpload(file, false);
            if (validationError != null) {
                return ResponseEntity.badRequest().body(Map.of("message", validationError));
            }
            Path dir = FileSecurityUtil.resolveContainedPath(EXERCISE_ROOT, EXERCISE_ROOT.resolve(exerciseId.toString()));
            Files.createDirectories(dir);
            String rawName = (file.getOriginalFilename() == null ? "exercise.jpg" : file.getOriginalFilename())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
            String rawMime = file.getContentType() != null ? file.getContentType() : "image/jpeg";
            FileCompressionService.CompressedFile compressed =
                compressionService.compress(file.getBytes(), rawName, rawMime);
            String ext = compressed.mimeType().contains("png") ? ".png"
                : compressed.mimeType().contains("webp") ? ".webp" : ".jpg";
            try (var stream = Files.list(dir)) {
                stream.forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) { }
                });
            }
            Path target = FileSecurityUtil.resolveContainedPath(dir, dir.resolve("photo" + ext));
            Files.write(target, compressed.bytes());
            return ResponseEntity.ok(Map.of(
                "message", "Exercise photo uploaded.",
                "photoUrl", "/api/client/exercises/" + exerciseId + "/photo?v=" + System.currentTimeMillis()
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Could not save exercise photo."));
        }
    }

    @PostMapping("/exercises/{exerciseId}/delete")
    public ResponseEntity<Map<String, Object>> deleteExercise(
        @PathVariable UUID exerciseId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        try {
            jdbc.update("UPDATE exercise SET is_active = FALSE WHERE id = ?", toBytes(exerciseId));
            return ResponseEntity.ok(Map.of("message", "Exercise removed."));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not delete exercise."));
        }
    }

    @PostMapping("/plans/{planId}/delete")
    public ResponseEntity<Map<String, Object>> deletePlan(
        @PathVariable UUID planId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        try {
            if (staff.getRole() == User.Role.ADMIN) {
                jdbc.update("UPDATE workout_plan SET is_active = FALSE WHERE id = ?", toBytes(planId));
            } else {
                jdbc.update("UPDATE workout_plan SET is_active = FALSE WHERE id = ? AND trainer_id = ?", toBytes(planId), toBytes(staff.getId()));
            }
            return ResponseEntity.ok(Map.of("message", "Workout plan deleted."));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not delete plan."));
        }
    }

    @PostMapping("/plans")
    @Transactional
    public ResponseEntity<Map<String, Object>> createPlan(
        @RequestBody CreatePlanRequest payload,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        if (payload == null || payload.title() == null || payload.title().trim().length() < 2) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter a workout plan title."));
        }
        if (payload.exercises() == null || payload.exercises().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Add at least one exercise to the workout plan."));
        }

        UUID planId = UUID.randomUUID();
        byte[] planBytes = toBytes(planId);
        byte[] clientBytes = parseUuidBytes(payload.clientId());

        String planCategory = payload.category() != null ? payload.category().trim() : "";
        if (planCategory.isEmpty()) {
            // Auto-derive category from the first exercise (e.g. "Dumbbell Chest")
            for (PlanExerciseInput ex : payload.exercises()) {
                byte[] exBytes = parseUuidBytes(ex.exerciseId());
                if (exBytes == null) continue;
                try {
                    List<Map<String, Object>> exRows = jdbc.queryForList(
                        "SELECT muscle_group, COALESCE(equipment, '') AS equipment FROM exercise WHERE id = ? LIMIT 1",
                        exBytes
                    );
                    if (!exRows.isEmpty()) {
                        String mg = exRows.get(0).get("muscle_group") != null ? String.valueOf(exRows.get(0).get("muscle_group")) : "";
                        String eq = exRows.get(0).get("equipment") != null ? String.valueOf(exRows.get(0).get("equipment")) : "";
                        planCategory = MembershipStatusService.buildWorkoutCategory(eq, mg);
                        break;
                    }
                } catch (DataAccessException ignored) { }
            }
        }
        if (planCategory.length() > 80) planCategory = planCategory.substring(0, 80);

        jdbc.update(
            "INSERT INTO workout_plan (id, trainer_id, client_id, title, category, notes, is_template, is_active) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
            planBytes,
            toBytes(staff.getId()),
            clientBytes,
            payload.title().trim(),
            planCategory.isEmpty() ? null : planCategory,
            payload.notes() != null && !payload.notes().isBlank() ? payload.notes().trim() : null,
            clientBytes == null
        );

        int order = 1;
        for (PlanExerciseInput ex : payload.exercises()) {
            byte[] exBytes = parseUuidBytes(ex.exerciseId());
            if (exBytes == null) continue;
            int sets = Math.max(1, Math.min(50, ex.targetSets() > 0 ? ex.targetSets() : 3));
            String reps = (ex.targetReps() != null && !ex.targetReps().isBlank()) ? ex.targetReps().trim() : "8-12";
            if (reps.length() > 30) reps = reps.substring(0, 30);
            int rest = Math.max(0, Math.min(3600, ex.restSeconds() >= 0 ? ex.restSeconds() : 90));
            String notes = (ex.coachNotes() != null && !ex.coachNotes().isBlank()) ? ex.coachNotes().trim() : null;

            jdbc.update(
                "INSERT INTO workout_plan_exercise (id, plan_id, exercise_id, sort_order, target_sets, target_reps, rest_seconds, coach_notes) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                toBytes(UUID.randomUUID()), planBytes, exBytes, order++, sets, reps, rest, notes
            );
        }

        return ResponseEntity.ok(Map.of("message", "Workout plan created: " + payload.title().trim(), "planId", planId.toString()));
    }

    @GetMapping("/plans/{planId}")
    public ResponseEntity<Map<String, Object>> getPlanDetails(
        @PathVariable UUID planId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        byte[] planBytes = toBytes(planId);
        List<Map<String, Object>> plans = staff.getRole() == User.Role.ADMIN
            ? jdbc.queryForList(
                "SELECT BIN_TO_UUID(id) AS id, title, COALESCE(category, '') AS category, COALESCE(notes, '') AS notes " +
                "FROM workout_plan WHERE id = ? AND is_active = TRUE LIMIT 1",
                planBytes
            )
            : jdbc.queryForList(
                "SELECT BIN_TO_UUID(id) AS id, title, COALESCE(category, '') AS category, COALESCE(notes, '') AS notes " +
                "FROM workout_plan WHERE id = ? AND (trainer_id = ? OR client_id IS NULL) AND is_active = TRUE LIMIT 1",
                planBytes, toBytes(staff.getId())
            );
        if (plans.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Workout not found."));
        }
        Map<String, Object> plan = new HashMap<>(plans.get(0));
        List<Map<String, Object>> items = jdbc.queryForList(
            "SELECT BIN_TO_UUID(wpe.id) AS id, BIN_TO_UUID(wpe.exercise_id) AS exerciseId, e.name, " +
            "wpe.target_sets AS targetSets, COALESCE(wpe.target_reps, '10-12') AS targetReps, " +
            "wpe.rest_seconds AS restSeconds, COALESCE(wpe.coach_notes, '') AS coachNotes " +
            "FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id " +
            "WHERE wpe.plan_id = ? ORDER BY wpe.sort_order ASC",
            planBytes
        );
        for (Map<String, Object> item : items) {
            String exId = String.valueOf(item.get("exerciseId"));
            String exName = String.valueOf(item.get("name"));
            item.put("photoUrl", TrainerQueryService.resolveExercisePhotoUrl(exId, exName));
        }
        plan.put("exercises", items);
        return ResponseEntity.ok(plan);
    }

    @PutMapping("/plans/{planId}")
    public ResponseEntity<Map<String, Object>> updatePlanDetails(
        @PathVariable UUID planId,
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        byte[] planBytes = toBytes(planId);
        Integer allowed = staff.getRole() == User.Role.ADMIN
            ? jdbc.queryForObject("SELECT COUNT(*) FROM workout_plan WHERE id = ? AND is_active = TRUE", Integer.class, planBytes)
            : jdbc.queryForObject("SELECT COUNT(*) FROM workout_plan WHERE id = ? AND (trainer_id = ? OR client_id IS NULL) AND is_active = TRUE", Integer.class, planBytes, toBytes(staff.getId()));
        if (allowed == null || allowed == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Workout not found or access denied."));
        }
        if (body != null && body.get("notes") != null) {
            jdbc.update("UPDATE workout_plan SET notes = ? WHERE id = ?", String.valueOf(body.get("notes")).trim(), planBytes);
        }
        if (body != null && body.get("exercises") instanceof List<?> rawList) {
            for (Object obj : rawList) {
                if (!(obj instanceof Map<?, ?> row)) continue;
                byte[] itemBytes = parseUuidBytes(row.get("id") != null ? String.valueOf(row.get("id")) : null);
                if (itemBytes == null) continue;
                int sets = 3;
                try {
                    sets = Math.max(1, Math.min(50, Integer.parseInt(String.valueOf(row.get("targetSets")))));
                } catch (Exception ignored) { }
                String reps = row.get("targetReps") != null ? String.valueOf(row.get("targetReps")).trim() : "10-12";
                if (reps.isEmpty()) reps = "10-12";
                if (reps.length() > 30) reps = reps.substring(0, 30);
                int rest = 60;
                try {
                    rest = Math.max(0, Math.min(3600, Integer.parseInt(String.valueOf(row.get("restSeconds")))));
                } catch (Exception ignored) { }
                String cue = row.get("coachNotes") != null ? String.valueOf(row.get("coachNotes")).trim() : "";
                jdbc.update(
                    "UPDATE workout_plan_exercise SET target_sets = ?, target_reps = ?, rest_seconds = ?, coach_notes = ? WHERE id = ? AND plan_id = ?",
                    sets, reps, rest, cue.isEmpty() ? null : cue, itemBytes, planBytes
                );
            }
        }
        return ResponseEntity.ok(Map.of("message", "Workout updated!"));
    }

    @PostMapping("/schedule")
    public ResponseEntity<Map<String, Object>> scheduleWorkout(
        @RequestBody Map<String, Object> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Schedule details required."));
        }

        List<byte[]> clientBytesList = new ArrayList<>();
        if (body.get("clientIds") instanceof List<?> rawIds) {
            for (Object item : rawIds) {
                UUID cid = parseUuid(String.valueOf(item));
                if (cid != null) clientBytesList.add(toBytes(cid));
            }
        }
        if (clientBytesList.isEmpty() && body.get("clientId") != null) {
            UUID cid = parseUuid(String.valueOf(body.get("clientId")));
            if (cid != null) clientBytesList.add(toBytes(cid));
        }

        List<byte[]> planBytesList = new ArrayList<>();
        if (body.get("planIds") instanceof List<?> rawPlanIds) {
            for (Object item : rawPlanIds) {
                byte[] pb = parseUuidBytes(item != null ? String.valueOf(item) : null);
                if (pb != null) planBytesList.add(pb);
            }
        }
        if (planBytesList.isEmpty()) {
            byte[] singlePlan = parseUuidBytes(body.get("planId") != null ? String.valueOf(body.get("planId")) : null);
            if (singlePlan != null) planBytesList.add(singlePlan);
        }
        if (clientBytesList.isEmpty() || planBytesList.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select at least one client and at least one workout."));
        }

        List<String> dateStrings = new ArrayList<>();
        if (body.get("dates") instanceof List<?> rawDates) {
            for (Object d : rawDates) {
                String s = d != null ? String.valueOf(d).trim() : "";
                if (!s.isBlank()) dateStrings.add(s);
            }
        }
        if (dateStrings.isEmpty()) {
            String dateStr = body.get("date") != null && !String.valueOf(body.get("date")).isBlank()
                ? String.valueOf(body.get("date")).trim()
                : LocalDate.now(IST).plusDays(1).toString();
            dateStrings.add(dateStr);
        }

        String timeStr = body.get("time") != null && !String.valueOf(body.get("time")).isBlank()
            ? String.valueOf(body.get("time")).trim()
            : "07:00";
        List<LocalDateTime> scheduledTimes = new ArrayList<>();
        try {
            LocalTime t = LocalTime.parse(timeStr);
            for (String ds : dateStrings) {
                scheduledTimes.add(LocalDateTime.of(LocalDate.parse(ds), t));
            }
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Enter valid schedule date(s)."));
        }

        int durationMin = 45;
        if (body.get("durationMin") != null && !String.valueOf(body.get("durationMin")).isBlank()) {
            try {
                durationMin = Math.max(5, Math.min(300, Integer.parseInt(String.valueOf(body.get("durationMin")))));
            } catch (NumberFormatException ignored) { }
        }
        String note = body.get("trainerNote") != null ? String.valueOf(body.get("trainerNote")).trim() : "";

        try {
            UUID firstScheduleId = null;
            int totalCreated = 0;
            for (byte[] clientBytes : clientBytesList) {
                jdbc.update(
                    "INSERT INTO trainer_client (trainer_id, client_id, status, started_at) VALUES (?, ?, 'ACTIVE', CURDATE()) " +
                    "ON DUPLICATE KEY UPDATE status = 'ACTIVE'",
                    toBytes(staff.getId()), clientBytes
                );

                for (byte[] planBytes : planBytesList) {
                    for (LocalDateTime scheduledAt : scheduledTimes) {
                        UUID scheduleId = UUID.randomUUID();
                        if (firstScheduleId == null) firstScheduleId = scheduleId;
                        jdbc.update(
                            "INSERT INTO workout_schedule (id, trainer_id, client_id, plan_id, scheduled_at, duration_min, status, trainer_note) " +
                            "VALUES (?, ?, ?, ?, ?, ?, 'SCHEDULED', ?)",
                            toBytes(scheduleId), toBytes(staff.getId()), clientBytes, planBytes, scheduledAt, durationMin,
                            note.isEmpty() ? null : note
                        );
                        totalCreated++;
                    }
                }

                String summaryDate = dateStrings.size() == 1 ? dateStrings.get(0) : (dateStrings.size() + " days");
                String pushTitle = "New Workout Scheduled";
                String pushBody = "Coach " + staff.getFullName() + " scheduled a workout for " + summaryDate;
                jdbc.update(
                    "INSERT INTO app_notification (id, user_id, kind, title, body, target_url) VALUES (?, ?, 'WORKOUT', ?, ?, ?)",
                    toBytes(UUID.randomUUID()),
                    clientBytes,
                    pushTitle,
                    pushBody,
                    "/client/workout-schedule"
                );
                ByteBuffer bb = ByteBuffer.wrap(clientBytes);
                UUID clientUuid = new UUID(bb.getLong(), bb.getLong());
                webPushService.sendToUser(clientUuid, pushTitle, pushBody, "/client/workout-schedule");
            }
            return ResponseEntity.ok(Map.of(
                "message", "Scheduled " + totalCreated + " workout session" + (totalCreated == 1 ? "" : "s") + "!",
                "scheduleId", firstScheduleId != null ? firstScheduleId.toString() : "",
                "scheduledCount", totalCreated
            ));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not schedule workout."));
        }
    }

    @PostMapping("/schedule/{scheduleId}/attendance")
    @Transactional
    public ResponseEntity<Map<String, Object>> markAttendance(
        @PathVariable UUID scheduleId,
        @RequestBody Map<String, String> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        String rawStatus = body != null && body.get("status") != null ? body.get("status").toUpperCase(Locale.ROOT) : "PRESENT";
        String safeStatus = switch (rawStatus) {
            case "PRESENT", "ABSENT", "CANCELLED", "SCHEDULED" -> rawStatus;
            default -> "PRESENT";
        };
        byte[] scheduleBytes = toBytes(scheduleId);

        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT client_id, trainer_id FROM workout_schedule WHERE id = ? LIMIT 1",
            scheduleBytes
        );
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Scheduled session not found."));
        }
        byte[] scheduleTrainerBytes = (byte[]) rows.get(0).get("trainer_id");
        if (staff.getRole() != User.Role.ADMIN && scheduleTrainerBytes != null
            && !java.util.Arrays.equals(scheduleTrainerBytes, toBytes(staff.getId()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "You can only mark attendance for your own scheduled sessions."));
        }
        byte[] clientBytes = (byte[]) rows.get(0).get("client_id");

        jdbc.update("UPDATE workout_schedule SET status = ? WHERE id = ?", safeStatus, scheduleBytes);
        jdbc.update(
            "INSERT INTO attendance_record (id, schedule_id, client_id, status, marked_by, responded_at) " +
            "VALUES (?, ?, ?, ?, ?, NOW(6)) " +
            "ON DUPLICATE KEY UPDATE status = VALUES(status), marked_by = VALUES(marked_by), responded_at = NOW(6)",
            toBytes(UUID.randomUUID()), scheduleBytes, clientBytes, safeStatus, toBytes(staff.getId())
        );

        return ResponseEntity.ok(Map.of("message", "Attendance marked as " + safeStatus));
    }

    @PostMapping("/videos")
    public ResponseEntity<Map<String, Object>> addVideo(
        @RequestBody Map<String, String> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        String title = body != null ? body.get("title") : null;
        String muscleGroup = body != null ? body.get("muscleGroup") : null;
        String youtubeUrl = body != null ? body.get("youtubeUrl") : null;
        try {
            videoService.addVideo(staff.getId(), title, muscleGroup, youtubeUrl);
            return ResponseEntity.ok(Map.of("message", "YouTube video added to your library."));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/videos/{videoId}/delete")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteVideo(
        @PathVariable UUID videoId,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        try {
            byte[] videoBytes = toBytes(videoId);
            int updated = staff.getRole() == User.Role.ADMIN
                ? jdbc.update("UPDATE training_video SET is_active = FALSE WHERE id = ?", videoBytes)
                : jdbc.update("UPDATE training_video SET is_active = FALSE WHERE id = ? AND trainer_id = ?", videoBytes, toBytes(staff.getId()));
            if (updated == 0) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Video not found."));
            }
            jdbc.update("UPDATE shared_video_access SET revoked_at = NOW(6) WHERE video_id = ? AND revoked_at IS NULL", videoBytes);
            return ResponseEntity.ok(Map.of("message", "Video deleted from library."));
        } catch (DataAccessException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Could not delete video."));
        }
    }

    @PostMapping("/videos/{videoId}/share")
    public ResponseEntity<Map<String, Object>> shareVideo(
        @PathVariable UUID videoId,
        @RequestBody Map<String, String> body,
        HttpServletRequest request
    ) {
        User staff = requireStaff(request);
        if (staff == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Trainer authorization required."));
        }
        UUID clientId = parseUuid(body != null ? body.get("clientId") : null);
        if (clientId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select a client to share this video with."));
        }
        try {
            // Auto-link trainer-client if not yet linked so sharing works seamlessly
            if (staff.getRole() == User.Role.TRAINER) {
                jdbc.update(
                    "INSERT INTO trainer_client (trainer_id, client_id, status, started_at) VALUES (?, ?, 'ACTIVE', CURDATE()) " +
                    "ON DUPLICATE KEY UPDATE status = 'ACTIVE'",
                    toBytes(staff.getId()), toBytes(clientId)
                );
            }
            videoService.shareVideo(staff.getId(), videoId, clientId);
            return ResponseEntity.ok(Map.of("message", "Video shared for 24 hours!"));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    private User requireStaff(HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return null;
        User user = users.findById(uid).orElse(null);
        if (user == null || user.getStatus() != User.Status.ACTIVE) return null;
        if (user.getRole() != User.Role.TRAINER && user.getRole() != User.Role.ADMIN) return null;
        return user;
    }

    private static boolean isTrue(Object val) {
        if (val instanceof Boolean b) return b;
        if (val instanceof Number n) return n.intValue() != 0;
        return "true".equalsIgnoreCase(String.valueOf(val));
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
        if (fullName == null || fullName.isBlank()) return "Coach";
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "TR";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try { return UUID.fromString(raw.trim()); } catch (IllegalArgumentException ex) { return null; }
    }

    private static byte[] parseUuidBytes(String raw) {
        UUID u = parseUuid(raw);
        return u != null ? toBytes(u) : null;
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer buf = ByteBuffer.wrap(new byte[16]);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return buf.array();
    }

    public record CreatePlanRequest(String title, String category, String notes, String clientId, List<PlanExerciseInput> exercises) { }
    public record PlanExerciseInput(String exerciseId, int targetSets, String targetReps, int restSeconds, String coachNotes) { }
}
