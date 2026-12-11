package com.aniket.aniketfitness.Controller;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

/** Serves today's assigned workout for the session user and handles one-shot batch submission. */
@Controller
public class WorkoutSessionController {
    private final JdbcTemplate jdbc;

    public WorkoutSessionController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/client/workout-session")
    public String viewWorkoutSession(HttpServletRequest request, Model model) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";

        byte[] uidBytes = toBytes(uid);
        String scheduleId = "";
        String planIdHex = "";
        String workoutTitle = "No Workout Assigned Today";
        int durationMin = 0;
        List<Map<String, Object>> exercises = Collections.emptyList();
        boolean alreadySubmitted = false;

        try {
            List<Map<String, Object>> schedules = jdbc.queryForList(
                "SELECT BIN_TO_UUID(ws.id) AS schedule_id, BIN_TO_UUID(ws.plan_id) AS plan_id_str, ws.plan_id, ws.duration_min, " +
                "COALESCE(wp.title, 'Assigned Workout') AS plan_title " +
                "FROM workout_schedule ws LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                "WHERE ws.client_id = ? AND DATE(ws.scheduled_at) = CURDATE() ORDER BY ws.scheduled_at LIMIT 1",
                uidBytes
            );
            if (!schedules.isEmpty()) {
                Map<String, Object> row = schedules.get(0);
                scheduleId = String.valueOf(row.get("schedule_id"));
                planIdHex = row.get("plan_id_str") == null ? "" : String.valueOf(row.get("plan_id_str"));
                workoutTitle = String.valueOf(row.get("plan_title"));
                if (row.get("duration_min") instanceof Number n) durationMin = n.intValue();
                byte[] planId = (byte[]) row.get("plan_id");
                if (planId != null) {
                    exercises = jdbc.queryForList(
                        "SELECT BIN_TO_UUID(e.id) AS exercise_id, e.name AS exercise_name, " +
                        "wpe.target_sets, wpe.target_reps, COALESCE(wpe.target_weight_kg, 0) AS target_weight_kg " +
                        "FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id " +
                        "WHERE wpe.plan_id = ? ORDER BY wpe.sort_order",
                        planId
                    );
                }
            }

            Number doneSessions = jdbc.queryForObject(
                "SELECT COUNT(*) FROM workout_session WHERE client_id = ? AND DATE(started_at) = CURDATE() AND completed_at IS NOT NULL",
                Number.class, uidBytes
            );
            alreadySubmitted = doneSessions != null && doneSessions.intValue() > 0;
        } catch (DataAccessException ignored) {
            // Optional workout tables may not be populated yet.
        }

        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        model.addAttribute("csrfToken", csrf != null ? csrf.getToken() : "");
        model.addAttribute("scheduleId", scheduleId);
        model.addAttribute("planId", planIdHex);
        model.addAttribute("workoutTitle", workoutTitle);
        model.addAttribute("durationMin", durationMin);
        model.addAttribute("exercises", exercises);
        model.addAttribute("alreadySubmitted", alreadySubmitted);
        return "client/workout-session";
    }

    @PostMapping("/client/workout-session/submit")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> submitWorkout(
        @RequestBody SubmitWorkoutRequest payload,
        HttpServletRequest request
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in first."));
        }
        if (payload == null || payload.exercises() == null || payload.exercises().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select at least one exercise to submit."));
        }

        byte[] uidBytes = toBytes(uid);
        Number existing = jdbc.queryForObject(
            "SELECT COUNT(*) FROM workout_session WHERE client_id = ? AND DATE(started_at) = CURDATE() AND completed_at IS NOT NULL",
            Number.class, uidBytes
        );
        if (existing != null && existing.intValue() > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "Today's workout is already submitted and locked."));
        }

        List<ExerciseSubmission> completed = payload.exercises().stream().filter(ExerciseSubmission::completed).toList();
        if (completed.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Tick at least one exercise before submitting."));
        }

        UUID sessionId = UUID.randomUUID();
        byte[] sessionBytes = toBytes(sessionId);
        byte[] scheduleBytes = parseUuidBytes(payload.scheduleId());
        byte[] planBytes = parseUuidBytes(payload.planId());

        jdbc.update(
            "INSERT INTO workout_session (id, schedule_id, client_id, plan_id, started_at, completed_at) " +
            "VALUES (?, ?, ?, ?, NOW(6), NOW(6))",
            sessionBytes, scheduleBytes, uidBytes, planBytes
        );

        long totalVolume = 0L;
        for (ExerciseSubmission ex : completed) {
            byte[] exBytes = parseUuidBytes(ex.exerciseId());
            if (exBytes == null) continue;
            int sets = Math.max(1, Math.min(20, ex.sets()));
            int reps = Math.max(0, Math.min(1000, ex.reps()));
            BigDecimal weight = ex.weightKg() != null && ex.weightKg().compareTo(BigDecimal.ZERO) >= 0
                ? ex.weightKg() : BigDecimal.ZERO;
            for (int s = 1; s <= sets; s++) {
                jdbc.update(
                    "INSERT INTO exercise_set (id, session_id, exercise_id, set_number, weight_kg, reps, recorded_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, NOW(6))",
                    toBytes(UUID.randomUUID()), sessionBytes, exBytes, s, weight, reps
                );
                totalVolume += Math.round(weight.doubleValue() * reps);
            }
        }

        if (scheduleBytes != null) {
            jdbc.update(
                "UPDATE workout_schedule SET status = 'PRESENT' WHERE id = ? AND client_id = ?",
                scheduleBytes, uidBytes
            );
        }

        return ResponseEntity.ok(Map.of(
            "message", "Workout completed and saved! It is now locked.",
            "totalVolumeKg", totalVolume
        ));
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

    public record SubmitWorkoutRequest(String scheduleId, String planId, List<ExerciseSubmission> exercises) { }
    public record ExerciseSubmission(String exerciseId, int sets, int reps, BigDecimal weightKg, boolean completed) { }
}
