package com.aniket.aniketfitness.Service;

import com.aniket.aniketfitness.model.Membership;
import com.aniket.aniketfitness.repository.MembershipRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Query service for client membership and assigned coach summaries. */
@Service
public class ClientDashboardQueryService {

    private final MembershipRepository memberships;
    private final JdbcTemplate jdbc;

    public ClientDashboardQueryService(MembershipRepository memberships, JdbcTemplate jdbc) {
        this.memberships = memberships;
        this.jdbc = jdbc;
    }

    public Map<String, Object> buildMembership(UUID userId, LocalDate today) {
        Membership membership = memberships.findTopByClientIdOrderByEndDateDesc(userId).orElse(null);
        return MembershipStatusService.evaluate(membership, today).toClientMap();
    }

    public Map<String, Object> buildCoach(byte[] uidBytes) {
        String coachName = "Aniket Singh";
        String coachHandle = "@fit_aniket0909";
        String coachEmail = "";
        String coachPhone = "";
        String coachAvatarUrl = null;
        try {
            List<Map<String, Object>> coaches = jdbc.queryForList(
                "SELECT BIN_TO_UUID(u.id) AS coach_id, u.display_name, u.email, u.phone_e164 FROM trainer_client tc " +
                "JOIN app_user u ON u.id = tc.trainer_id " +
                "WHERE tc.client_id = ? AND tc.status = 'ACTIVE' LIMIT 1",
                uidBytes
            );
            if (!coaches.isEmpty()) {
                Map<String, Object> row = coaches.get(0);
                if (row.get("display_name") != null) coachName = String.valueOf(row.get("display_name"));
                if (row.get("email") != null) coachEmail = String.valueOf(row.get("email"));
                if (row.get("phone_e164") != null) coachPhone = String.valueOf(row.get("phone_e164"));
                if (row.get("coach_id") != null) {
                    coachAvatarUrl = TrainerQueryService.resolveAvatarUrl(UUID.fromString(String.valueOf(row.get("coach_id"))));
                }
            }
        } catch (DataAccessException ignored) { }

        Map<String, Object> map = new HashMap<>();
        map.put("name", coachName);
        map.put("handle", coachHandle);
        map.put("email", coachEmail);
        map.put("phone", coachPhone);
        map.put("avatarUrl", coachAvatarUrl);
        map.put("initials", initials(coachName));
        return map;
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "CL";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }
}
