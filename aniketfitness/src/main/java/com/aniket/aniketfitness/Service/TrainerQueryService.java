package com.aniket.aniketfitness.Service;

import com.aniket.aniketfitness.model.ClientAsset;
import com.aniket.aniketfitness.model.Membership;
import com.aniket.aniketfitness.model.TrainingVideo;
import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.ClientAssetRepository;
import com.aniket.aniketfitness.repository.MembershipRepository;
import com.aniket.aniketfitness.util.FileSecurityUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Read-only query and aggregation service for the Trainer/Admin dashboard. */
@Service
public class TrainerQueryService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    private static final Path AVATAR_ROOT = Paths.get("uploads", "avatars");
    private static final Path EXERCISE_ROOT = Paths.get("uploads", "exercises");

    private final MembershipRepository memberships;
    private final ClientAssetRepository assets;
    private final VideoService videoService;
    private final JdbcTemplate jdbc;

    public TrainerQueryService(
        MembershipRepository memberships,
        ClientAssetRepository assets,
        VideoService videoService,
        JdbcTemplate jdbc
    ) {
        this.memberships = memberships;
        this.assets = assets;
        this.videoService = videoService;
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> fetchClients(byte[] staffBytes, LocalDate today) {
        List<Map<String, Object>> list = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT BIN_TO_UUID(u.id) AS id, u.display_name AS fullName, u.email, " +
                "COALESCE(u.phone_e164, '') AS phone, u.age, " +
                "COALESCE(cp.medical_notes, '') AS medicalNotes, COALESCE(cp.sex, '') AS sex, " +
                "EXISTS(SELECT 1 FROM trainer_client tc WHERE tc.trainer_id = ? AND tc.client_id = u.id AND tc.status = 'ACTIVE') AS assigned, " +
                "EXISTS(SELECT 1 FROM workout_session ws30 WHERE ws30.client_id = u.id AND ws30.started_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)) AS active30d, " +
                "(SELECT COUNT(*) FROM workout_session ws WHERE ws.client_id = u.id) AS totalSessions, " +
                "COALESCE(" +
                "  (SELECT COALESCE(wp.title, 'Workout Session') FROM workout_session ws2 LEFT JOIN workout_plan wp ON wp.id = ws2.plan_id WHERE ws2.client_id = u.id ORDER BY ws2.started_at DESC LIMIT 1), " +
                "  (SELECT COALESCE(wp.title, 'Assigned Workout') FROM workout_schedule wsch LEFT JOIN workout_plan wp ON wp.id = wsch.plan_id WHERE wsch.client_id = u.id ORDER BY wsch.scheduled_at DESC LIMIT 1), " +
                "  ''" +
                ") AS lastWorkoutTitle, " +
                "COALESCE(" +
                "  (SELECT DATE_FORMAT(ws2.started_at, '%d %b') FROM workout_session ws2 WHERE ws2.client_id = u.id ORDER BY ws2.started_at DESC LIMIT 1), " +
                "  (SELECT DATE_FORMAT(wsch.scheduled_at, '%d %b') FROM workout_schedule wsch WHERE wsch.client_id = u.id ORDER BY wsch.scheduled_at DESC LIMIT 1), " +
                "  ''" +
                ") AS lastWorkoutDate " +
                "FROM app_user u " +
                "LEFT JOIN client_profile cp ON cp.user_id = u.id " +
                "WHERE u.role = 'CLIENT' AND u.status = 'ACTIVE' AND u.deleted_at IS NULL " +
                "ORDER BY assigned DESC, u.display_name ASC",
                staffBytes
            );
            for (Map<String, Object> r : rows) {
                UUID cid = UUID.fromString(String.valueOf(r.get("id")));
                Membership m = memberships.findTopByClientIdOrderByEndDateDesc(cid).orElse(null);
                MembershipStatusService.Snapshot ms = MembershipStatusService.evaluate(m, today);

                Map<String, Object> item = new HashMap<>(r);
                item.put("initials", initials(String.valueOf(r.get("fullName"))));
                item.put("memberCode", "AF-" + cid.toString().substring(0, 4).toUpperCase(Locale.ROOT));
                item.put("assigned", isTrue(r.get("assigned")));
                boolean active30d = isTrue(r.get("active30d"));
                item.put("active30d", active30d);
                item.put("activeOrMember", ms.active());
                item.put("membershipActive", ms.active());
                item.put("membershipState", ms.state());
                item.put("membershipBadge", ms.badge());
                item.put("membershipPlan", ms.active() ? ms.planName() : (ms.state().equals("EXPIRED") ? "Expired" : "Inactive"));
                item.put("membershipDaysLeft", ms.active() ? ms.daysLeft() : 0);
                item.put("inGracePeriod", ms.inGracePeriod());
                item.put("overdueDays", ms.overdueDays());
                item.put("graceDaysLeft", ms.graceDaysLeft());
                item.put("delayedPayment", ms.delayedPayment());
                item.put("delayDays", ms.delayDays());
                item.put("delayNote", ms.delayNote());
                item.put("delayUntil", ms.delayedPayment() && ms.effectiveEndDate() != null
                    ? SHORT_DATE.format(ms.effectiveEndDate()) : "");
                item.put("graceEndDate", ms.graceEndDate() != null ? SHORT_DATE.format(ms.graceEndDate()) : "");

                List<ClientAsset> clientReports = assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(
                    cid, ClientAsset.AssetType.HEALTH_REPORT
                );
                List<ClientAsset> clientPhotos = assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(
                    cid, ClientAsset.AssetType.PROGRESS_PHOTO
                );
                item.put("reportCount", clientReports.size());
                item.put("photoCount", clientPhotos.size());
                List<Map<String, String>> photoPreviews = new ArrayList<>();
                for (int i = 0; i < Math.min(3, clientPhotos.size()); i++) {
                    ClientAsset cp = clientPhotos.get(i);
                    photoPreviews.add(Map.of(
                        "id", cp.getId().toString(),
                        "label", cp.getDescription() != null ? cp.getDescription() : "Progress",
                        "downloadUrl", "/api/trainer/clients/" + cid + "/assets/" + cp.getId() + "/download"
                    ));
                }
                item.put("photoPreviews", photoPreviews);
                item.put("avatarUrl", resolveAvatarUrl(cid));
                if (!clientReports.isEmpty()) {
                    ClientAsset latest = clientReports.get(0);
                    String note = latest.getDescription() != null && !latest.getDescription().isBlank()
                        ? latest.getDescription()
                        : latest.getOriginalName();
                    item.put("latestReportNote", note);
                    item.put("latestReportDate", SHORT_DATE.withZone(IST).format(latest.getCreatedAt()));
                } else {
                    item.put("latestReportNote", "");
                    item.put("latestReportDate", "");
                }
                list.add(item);
            }
        } catch (DataAccessException ignored) { }
        return list;
    }

    public List<Map<String, Object>> fetchExercises() {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT BIN_TO_UUID(id) AS id, name, muscle_group AS muscleGroup, COALESCE(equipment, '') AS equipment " +
                "FROM exercise WHERE is_active = TRUE ORDER BY muscle_group, name"
            );
            for (Map<String, Object> row : rows) {
                String id = String.valueOf(row.get("id"));
                String muscleGroup = row.get("muscleGroup") != null ? String.valueOf(row.get("muscleGroup")) : "";
                String equipment = row.get("equipment") != null ? String.valueOf(row.get("equipment")) : "";
                row.put("category", MembershipStatusService.buildWorkoutCategory(equipment, muscleGroup));
                String name = row.get("name") != null ? String.valueOf(row.get("name")) : "";
                row.put("photoUrl", resolveExercisePhotoUrl(id, name));
            }
            return rows;
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    public List<Map<String, Object>> fetchPlans(User staff, byte[] staffBytes) {
        try {
            String selectCols =
                "SELECT BIN_TO_UUID(wp.id) AS id, wp.title, COALESCE(wp.notes, '') AS notes, " +
                "COALESCE(wp.category, '') AS category, " +
                "COALESCE(u.display_name, 'Template') AS clientName, " +
                "(SELECT COUNT(*) FROM workout_plan_exercise wpe WHERE wpe.plan_id = wp.id) AS exerciseCount, " +
                "(SELECT BIN_TO_UUID(wpe.exercise_id) FROM workout_plan_exercise wpe WHERE wpe.plan_id = wp.id ORDER BY wpe.sort_order ASC LIMIT 1) AS firstExerciseId, " +
                "(SELECT e.name FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id WHERE wpe.plan_id = wp.id ORDER BY wpe.sort_order ASC LIMIT 1) AS firstExerciseName, " +
                "(SELECT e.muscle_group FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id WHERE wpe.plan_id = wp.id ORDER BY wpe.sort_order ASC LIMIT 1) AS firstMuscle, " +
                "(SELECT COALESCE(e.equipment, '') FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id WHERE wpe.plan_id = wp.id ORDER BY wpe.sort_order ASC LIMIT 1) AS firstEquipment ";
            String sql = staff.getRole() == User.Role.ADMIN
                ? selectCols + "FROM workout_plan wp LEFT JOIN app_user u ON u.id = wp.client_id " +
                  "WHERE wp.is_active = TRUE ORDER BY wp.updated_at DESC"
                : selectCols + "FROM workout_plan wp LEFT JOIN app_user u ON u.id = wp.client_id " +
                  "WHERE (wp.trainer_id = ? OR wp.client_id IS NULL) AND wp.is_active = TRUE ORDER BY wp.updated_at DESC";
            List<Map<String, Object>> rows = staff.getRole() == User.Role.ADMIN
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, staffBytes);
            for (Map<String, Object> row : rows) {
                String cat = row.get("category") != null ? String.valueOf(row.get("category")).trim() : "";
                if (cat.isEmpty()) {
                    String fm = row.get("firstMuscle") != null ? String.valueOf(row.get("firstMuscle")) : "";
                    String fe = row.get("firstEquipment") != null ? String.valueOf(row.get("firstEquipment")) : "";
                    cat = MembershipStatusService.buildWorkoutCategory(fe, fm);
                }
                row.put("category", cat);
                String fExId = row.get("firstExerciseId") != null ? String.valueOf(row.get("firstExerciseId")) : "";
                String fExName = row.get("firstExerciseName") != null ? String.valueOf(row.get("firstExerciseName")) : "";
                String title = row.get("title") != null ? String.valueOf(row.get("title")) : "";
                row.put("photoUrl", resolveExercisePhotoUrl(fExId, !fExName.isEmpty() ? fExName : title));
            }
            return rows;
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    public List<Map<String, Object>> fetchSchedule(User staff, byte[] staffBytes) {
        try {
            String filter = staff.getRole() == User.Role.ADMIN ? "" : "ws.trainer_id = ? AND ";
            String sql =
                "SELECT BIN_TO_UUID(ws.id) AS scheduleId, BIN_TO_UUID(ws.client_id) AS clientId, " +
                "u.display_name AS clientName, COALESCE(wp.title, 'Assigned Workout') AS planTitle, " +
                "COALESCE(wp.category, '') AS category, " +
                "DATE_FORMAT(ws.scheduled_at, '%a, %b %e') AS dateLabel, " +
                "TRIM(DATE_FORMAT(ws.scheduled_at, '%l:%i %p')) AS timeLabel, " +
                "COALESCE(ws.duration_min, 45) AS durationMin, ws.status, " +
                "COALESCE(ws.client_note, '') AS clientNote, " +
                "(DATE(ws.scheduled_at) = CURDATE()) AS isToday, " +
                "(ws.status = 'PRESENT' OR EXISTS(SELECT 1 FROM workout_session s WHERE s.schedule_id = ws.id)) AS completed " +
                "FROM workout_schedule ws " +
                "JOIN app_user u ON u.id = ws.client_id " +
                "LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                "WHERE " + filter + "ws.scheduled_at >= DATE_SUB(CURDATE(), INTERVAL 1 DAY) " +
                "ORDER BY ws.scheduled_at ASC LIMIT 40";
            return staff.getRole() == User.Role.ADMIN
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, staffBytes);
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    public List<Map<String, Object>> fetchRecentSessions(User staff, byte[] staffBytes) {
        try {
            String where = staff.getRole() == User.Role.ADMIN
                ? ""
                : "WHERE EXISTS (SELECT 1 FROM trainer_client tc WHERE tc.trainer_id = ? AND tc.client_id = s.client_id AND tc.status = 'ACTIVE') ";
            String sql =
                "SELECT BIN_TO_UUID(s.id) AS sessionId, u.display_name AS clientName, " +
                "COALESCE(wp.title, 'Workout Session') AS title, " +
                "DATE_FORMAT(s.started_at, '%d %b, %l:%i %p') AS dateLabel, " +
                "COUNT(es.id) AS totalSets, COALESCE(ROUND(SUM(es.weight_kg * es.reps)), 0) AS totalVolumeKg " +
                "FROM workout_session s " +
                "JOIN app_user u ON u.id = s.client_id " +
                "LEFT JOIN workout_plan wp ON wp.id = s.plan_id " +
                "LEFT JOIN exercise_set es ON es.session_id = s.id " +
                where +
                "GROUP BY s.id, u.display_name, wp.title, s.started_at " +
                "ORDER BY s.started_at DESC LIMIT 12";
            return staff.getRole() == User.Role.ADMIN
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, staffBytes);
        } catch (DataAccessException ex) {
            return Collections.emptyList();
        }
    }

    public List<Map<String, Object>> fetchTrainerVideos(UUID staffId) {
        try {
            List<TrainingVideo> list = videoService.getTrainerVideos(staffId);
            List<Map<String, Object>> out = new ArrayList<>();
            for (TrainingVideo v : list) {
                Map<String, Object> m = new HashMap<>();
                m.put("id", v.getId().toString());
                m.put("title", v.getTitle());
                m.put("muscleGroup", v.getMuscleGroup() != null ? v.getMuscleGroup() : "Training");
                m.put("youtubeVideoId", v.getYoutubeVideoId());
                out.add(m);
            }
            return out;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private static boolean isTrue(Object val) {
        if (val instanceof Boolean b) return b;
        if (val instanceof Number n) return n.intValue() != 0;
        return "true".equalsIgnoreCase(String.valueOf(val));
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "TR";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    public static String resolveAvatarUrl(UUID userId) {
        try {
            Path dir = FileSecurityUtil.resolveContainedPath(AVATAR_ROOT, AVATAR_ROOT.resolve(userId.toString()));
            if (!Files.isDirectory(dir)) return null;
            try (var stream = Files.list(dir)) {
                Path file = stream.filter(Files::isRegularFile).findFirst().orElse(null);
                if (file == null) return null;
                return "/api/client/coach-avatar/" + userId + "?v=" + Files.getLastModifiedTime(file).toMillis();
            }
        } catch (IOException | SecurityException ex) {
            return null;
        }
    }

    public static String resolveExercisePhotoUrl(String exerciseId) {
        return resolveExercisePhotoUrl(exerciseId, "");
    }

    public static String resolveExercisePhotoUrl(String exerciseId, String exerciseName) {
        if (exerciseId != null && !exerciseId.isBlank()) {
            try {
                Path dir = FileSecurityUtil.resolveContainedPath(EXERCISE_ROOT, EXERCISE_ROOT.resolve(exerciseId));
                if (Files.isDirectory(dir)) {
                    try (var stream = Files.list(dir)) {
                        Path file = stream.filter(Files::isRegularFile).findFirst().orElse(null);
                        if (file != null) {
                            return "/api/client/exercises/" + exerciseId + "/photo?v=" + Files.getLastModifiedTime(file).toMillis();
                        }
                    }
                }
            } catch (IOException | SecurityException ignored) { }
        }
        String key = exerciseName == null ? "" : exerciseName.trim().toLowerCase(Locale.ROOT);
        if (key.contains("incline") && key.contains("dumbbell")) return "/workouts/incline-dumbbell-press.jpg";
        if (key.contains("flat") && key.contains("dumbbell")) return "/workouts/flat-dumbbell-press.jpg";
        if (key.contains("dumbbell") && key.contains("press") && !key.contains("shoulder")) return "/workouts/flat-dumbbell-press.jpg";
        if (key.contains("bench press")) return "/workouts/barbell-bench-press.jpg";
        if (key.contains("lat pulldown")) return "/workouts/lat-pulldown.jpg";
        if (key.contains("cable row")) return "/workouts/seated-cable-row.jpg";
        if (key.contains("shoulder press")) return "/workouts/dumbbell-shoulder-press.jpg";
        if (key.contains("lateral raise")) return "/workouts/lateral-raises.jpg";
        if (key.contains("bicep") || key.contains("curl")) return "/workouts/bicep-curl.jpg";
        if (key.contains("tricep") || key.contains("pushdown")) return "/workouts/tricep-pushdown.jpg";
        if (key.contains("squat")) return "/workouts/barbell-squat.jpg";
        if (key.contains("leg press")) return "/workouts/leg-press.jpg";
        if (key.contains("crunch") || key.contains("plank")) return "/workouts/cable-crunch.jpg";
        return null;
    }
}
