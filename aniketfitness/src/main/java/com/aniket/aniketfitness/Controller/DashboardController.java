package com.aniket.aniketfitness.Controller;

import com.aniket.aniketfitness.model.Membership;
import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.MembershipRepository;
import com.aniket.aniketfitness.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.ByteBuffer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the session-isolated client dashboard with live workout, goal, membership, and coach data. */
@Controller
public class DashboardController {
    private static final DateTimeFormatter DATE_HEADER = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final double RING_CIRCUMFERENCE = 213.6;

    private final UserRepository users;
    private final MembershipRepository memberships;
    private final JdbcTemplate jdbc;

    public DashboardController(UserRepository users, MembershipRepository memberships, JdbcTemplate jdbc) {
        this.users = users;
        this.memberships = memberships;
        this.jdbc = jdbc;
    }

    @GetMapping("/dashboard")
    public String dashboardRedirect(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object role = session == null ? null : session.getAttribute("AUTH_ROLE");
        if ("TRAINER".equals(role) || "ADMIN".equals(role)) return "redirect:/trainer/dashboard";
        if (session != null && session.getAttribute("AUTH_USER_ID") != null) return "redirect:/client/dashboard";
        return "redirect:/login?error=auth";
    }

    @GetMapping("/client/dashboard")
    public String clientDashboard(HttpServletRequest request, Model model) {
        UUID userId = sessionUserId(request);
        if (userId == null) return "redirect:/login?error=auth";

        User user = users.findById(userId).orElse(null);
        if (user == null) return "redirect:/login?error=auth";

        ZoneId zone = resolveZone(user.getTimezone());
        ZonedDateTime now = ZonedDateTime.now(zone);
        byte[] uidBytes = toBytes(userId);
        LocalDate today = now.toLocalDate();

        model.addAttribute("todayDate", DATE_HEADER.format(today));
        model.addAttribute("greeting", greetingFor(now.toLocalTime()));
        model.addAttribute("userName", firstName(user.getFullName()));
        model.addAttribute("fullName", user.getFullName());
        model.addAttribute("memberCode", "#ANF" + user.getId().toString().substring(0, 4).toUpperCase(Locale.ROOT));
        boolean activePlan = isMembershipActive(userId, today);
        model.addAttribute("membershipStatus", activePlan ? "Active" : "Inactive");

        populateWorkoutAndProgress(uidBytes, model);
        populateCoach(uidBytes, model);
        return "client/dashboard";
    }

    @GetMapping("/client/profile")
    public String clientProfile(HttpServletRequest request, Model model) {
        UUID userId = sessionUserId(request);
        if (userId == null) return "redirect:/login?error=auth";

        User user = users.findById(userId).orElse(null);
        if (user == null) return "redirect:/login?error=auth";

        ZoneId zone = resolveZone(user.getTimezone());
        LocalDate today = LocalDate.now(zone);
        HttpSession session = request.getSession(false);
        Object pic = session == null ? null : session.getAttribute("loggedInUserPicture");

        model.addAttribute("user", user);
        model.addAttribute("avatarUrl", pic instanceof String s && !s.isBlank() ? s : null);
        model.addAttribute("memberCode", "ANF" + user.getId().toString().substring(0, 4).toUpperCase(Locale.ROOT));

        Membership membership = memberships.findTopByClientIdOrderByEndDateDesc(userId).orElse(null);
        boolean active = membership != null
            && membership.getStatus() == Membership.Status.ACTIVE
            && !membership.getEndDate().isBefore(today);

        model.addAttribute("membershipActive", active);
        if (active) {
            long daysLeft = ChronoUnit.DAYS.between(today, membership.getEndDate());
            model.addAttribute("membershipPlan", membership.getPlanName());
            model.addAttribute("membershipBadge", daysLeft + " days left");
            model.addAttribute("lastPaidLabel", membership.getLastPaidAt() != null ? FULL_DATE.format(membership.getLastPaidAt()) : "—");
            model.addAttribute("validUntilLabel", "Active until " + FULL_DATE.format(membership.getEndDate()));
        } else {
            model.addAttribute("membershipPlan", "Membership Deactivated");
            model.addAttribute("membershipBadge", "Inactive");
            model.addAttribute("lastPaidLabel", membership != null && membership.getLastPaidAt() != null ? FULL_DATE.format(membership.getLastPaidAt()) : "No active payment");
            model.addAttribute("validUntilLabel", "No active plan — activate below to continue");
        }
        return "client/profile";
    }

    @GetMapping("/client/attendance")
    public String clientAttendance(HttpServletRequest request, Model model) {
        UUID userId = sessionUserId(request);
        if (userId == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        byte[] uidBytes = toBytes(userId);
        int attendedDays = 0;
        boolean attendedToday = false;
        try {
            Number monthCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT DATE(started_at)) FROM workout_session " +
                "WHERE client_id = ? AND YEAR(started_at) = YEAR(CURDATE()) AND MONTH(started_at) = MONTH(CURDATE())",
                Number.class, uidBytes
            );
            attendedDays = monthCount == null ? 0 : monthCount.intValue();
            Number todayCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM workout_session WHERE client_id = ? AND DATE(started_at) = CURDATE()",
                Number.class, uidBytes
            );
            attendedToday = todayCount != null && todayCount.intValue() > 0;
        } catch (DataAccessException ignored) { }

        int daysElapsed = Math.max(1, today.getDayOfMonth());
        int pct = (int) Math.min(100, Math.round((attendedDays * 100.0) / daysElapsed));
        model.addAttribute("monthLabel", DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH).format(today));
        model.addAttribute("attendedDays", attendedDays);
        model.addAttribute("daysInMonth", daysElapsed);
        model.addAttribute("attendancePct", pct);
        model.addAttribute("attendedToday", attendedToday);
        return "client/attendance";
    }

    private boolean isMembershipActive(UUID userId, LocalDate today) {
        return memberships.findTopByClientIdOrderByEndDateDesc(userId)
            .filter(m -> m.getStatus() == Membership.Status.ACTIVE && !m.getEndDate().isBefore(today))
            .isPresent();
    }

    private void populateWorkoutAndProgress(byte[] uidBytes, Model model) {
        String workoutTitle = "No Workout Scheduled";
        String scheduleTime = "Today";
        int durationMin = 0;
        String attendanceStatus = "Pending";
        List<Map<String, Object>> todayTasks = Collections.emptyList();
        int completedExercises = 0;
        int totalExercises = 0;
        long todayVolumeKg = 0L;
        int todaySets = 0;
        int streakDays = 0;

        try {
            List<Map<String, Object>> schedules = jdbc.queryForList(
                "SELECT ws.id, ws.plan_id, ws.duration_min, ws.status, DATE_FORMAT(ws.scheduled_at, '%l:%i %p') AS time_label, " +
                "COALESCE(wp.title, 'Scheduled Workout') AS plan_title " +
                "FROM workout_schedule ws LEFT JOIN workout_plan wp ON wp.id = ws.plan_id " +
                "WHERE ws.client_id = ? AND DATE(ws.scheduled_at) = CURDATE() ORDER BY ws.scheduled_at LIMIT 1",
                uidBytes
            );
            if (!schedules.isEmpty()) {
                Map<String, Object> row = schedules.get(0);
                workoutTitle = String.valueOf(row.get("plan_title"));
                scheduleTime = String.valueOf(row.get("time_label")).trim();
                Object dur = row.get("duration_min");
                if (dur instanceof Number n) durationMin = n.intValue();
                attendanceStatus = String.valueOf(row.get("status"));
                byte[] planId = (byte[]) row.get("plan_id");
                if (planId != null) {
                    todayTasks = jdbc.queryForList(
                        "SELECT e.name AS exercise_name, wpe.target_sets, wpe.target_reps " +
                        "FROM workout_plan_exercise wpe JOIN exercise e ON e.id = wpe.exercise_id " +
                        "WHERE wpe.plan_id = ? ORDER BY wpe.sort_order",
                        planId
                    );
                    totalExercises = todayTasks.size();
                }
            }

            Number doneCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT es.exercise_id) FROM exercise_set es " +
                "JOIN workout_session s ON s.id = es.session_id " +
                "WHERE s.client_id = ? AND DATE(es.recorded_at) = CURDATE()",
                Number.class, uidBytes
            );
            completedExercises = doneCount == null ? 0 : doneCount.intValue();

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
        } catch (DataAccessException ignored) {
            // Optional workout tables may not be seeded yet in fresh environments.
        }

        int goalPercent = totalExercises > 0
            ? (int) Math.min(100, Math.round((completedExercises * 100.0) / totalExercises))
            : (todaySets > 0 ? 100 : 0);
        double dashOffset = RING_CIRCUMFERENCE * (1.0 - (goalPercent / 100.0));

        model.addAttribute("workoutTitle", workoutTitle);
        model.addAttribute("scheduleTime", scheduleTime);
        model.addAttribute("durationMin", durationMin);
        model.addAttribute("todayTasks", todayTasks);
        model.addAttribute("completedExercises", completedExercises);
        model.addAttribute("totalExercises", totalExercises);
        model.addAttribute("goalPercent", goalPercent);
        model.addAttribute("ringDashOffset", String.format(Locale.ROOT, "%.1f", dashOffset));
        model.addAttribute("todayVolumeKg", todayVolumeKg);
        model.addAttribute("todaySets", todaySets);
        model.addAttribute("streakDays", streakDays);
        model.addAttribute("attendanceStatus", attendanceStatus);
    }

    private void populateCoach(byte[] uidBytes, Model model) {
        String coachName = "Coach Aniket";
        String coachHandle = "@fit_aniket0909";
        try {
            List<Map<String, Object>> coaches = jdbc.queryForList(
                "SELECT u.display_name FROM trainer_client tc JOIN app_user u ON u.id = tc.trainer_id " +
                "WHERE tc.client_id = ? AND tc.status = 'ACTIVE' LIMIT 1",
                uidBytes
            );
            if (!coaches.isEmpty()) {
                coachName = String.valueOf(coaches.get(0).get("display_name"));
            }
        } catch (DataAccessException ignored) {
            // Keep default coach display if trainer_client is not yet populated.
        }
        model.addAttribute("coachName", coachName);
        model.addAttribute("coachHandle", coachHandle);
    }

    public static UUID sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object raw = session.getAttribute("AUTH_USER_ID");
        if (!(raw instanceof String s) || s.isBlank()) return null;
        try { return UUID.fromString(s); } catch (IllegalArgumentException ex) { return null; }
    }

    private static ZoneId resolveZone(String tz) {
        try { return (tz != null && !tz.isBlank()) ? ZoneId.of(tz) : ZoneId.of("Asia/Kolkata"); }
        catch (Exception ex) { return ZoneId.of("Asia/Kolkata"); }
    }

    private static String greetingFor(LocalTime time) {
        int h = time.getHour();
        if (h < 12) return "Good Morning";
        if (h < 17) return "Good Afternoon";
        return "Good Evening";
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "Member";
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer buf = ByteBuffer.wrap(new byte[16]);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return buf.array();
    }
}
