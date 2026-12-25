package com.aniket.aniketfitness.Service;

import java.nio.ByteBuffer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Sends daily 8:00 AM IST membership renewal reminders (in-app + Web Push)
 * when a member's active plan has 5 days down to 0 days remaining, including
 * on the exact expiration date.
 */
@Service
public class MembershipReminderService {

    private static final Logger log = LoggerFactory.getLogger(MembershipReminderService.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final JdbcTemplate jdbc;
    private final WebPushService webPushService;

    public MembershipReminderService(JdbcTemplate jdbc, WebPushService webPushService) {
        this.jdbc = jdbc;
        this.webPushService = webPushService;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    public int sendDailyMembershipReminders() {
        return sendRemindersForDate(LocalDate.now(IST));
    }

    public int sendRemindersForDate(LocalDate today) {
        LocalDate maxEnd = today.plusDays(5);
        LocalDate minEnd = today.minusDays(MembershipStatusService.GRACE_DAYS);
        int sent = 0;
        try {
            List<Map<String, Object>> dueRows = jdbc.queryForList(
                "SELECT cm.client_id, cm.plan_name, cm.end_date, cm.delay_days, cm.delay_payment_until " +
                "FROM client_membership cm " +
                "WHERE cm.status = 'ACTIVE' " +
                "AND GREATEST(cm.end_date, COALESCE(cm.delay_payment_until, cm.end_date)) >= ? " +
                "AND GREATEST(cm.end_date, COALESCE(cm.delay_payment_until, cm.end_date)) <= ?",
                java.sql.Date.valueOf(minEnd),
                java.sql.Date.valueOf(maxEnd)
            );
            for (Map<String, Object> row : dueRows) {
                byte[] cidBytes = (byte[]) row.get("client_id");
                if (cidBytes == null) continue;
                UUID clientId = fromBytes(cidBytes);
                LocalDate baseEnd = ((java.sql.Date) row.get("end_date")).toLocalDate();
                Object delayUntilObj = row.get("delay_payment_until");
                int delayDays = row.get("delay_days") instanceof Number n ? n.intValue() : 0;
                boolean hasDelay = delayUntilObj instanceof java.sql.Date d && delayDays > 0 && d.toLocalDate().isAfter(baseEnd);
                LocalDate effectiveEnd = hasDelay ? ((java.sql.Date) delayUntilObj).toLocalDate() : baseEnd;
                LocalDate graceEnd = effectiveEnd.plusDays(MembershipStatusService.GRACE_DAYS);

                long daysLeft = ChronoUnit.DAYS.between(today, effectiveEnd);
                String dateLabel = DATE_FMT.format(effectiveEnd);
                String graceDateLabel = DATE_FMT.format(graceEnd);

                String title;
                String body;
                if (daysLeft < 0) {
                    long overdueDay = Math.abs(daysLeft);
                    title = hasDelay
                        ? "Delay Payment Overdue (Day " + overdueDay + "/" + MembershipStatusService.GRACE_DAYS + ")"
                        : "Membership Overdue (Day " + overdueDay + "/" + MembershipStatusService.GRACE_DAYS + ")";
                    body = "Your membership is in its " + MembershipStatusService.GRACE_DAYS
                        + "-day overdue grace period and expires after " + graceDateLabel + ". Please pay to keep access.";
                } else if (daysLeft == 0) {
                    title = hasDelay ? "Delay Payment Due Today" : "Membership Expires Today";
                    body = "Your AniketFitness membership expires today (" + dateLabel + "), with "
                        + MembershipStatusService.GRACE_DAYS + " overdue grace days until " + graceDateLabel + ". Please renew it.";
                } else {
                    title = hasDelay
                        ? "Delay Payment Due in " + daysLeft + " Day" + (daysLeft == 1 ? "" : "s")
                        : "Membership Due in " + daysLeft + " Day" + (daysLeft == 1 ? "" : "s");
                    body = hasDelay
                        ? "Your Delay Payment extension ends on " + dateLabel + " (" + daysLeft + " days left). Please complete payment."
                        : "Your AniketFitness membership expires on " + dateLabel + " (" + daysLeft + " days left). Please renew it.";
                }

                jdbc.update(
                    "INSERT INTO app_notification (id, user_id, kind, title, body, target_url) VALUES (?, ?, 'SYSTEM', ?, ?, ?)",
                    toBytes(UUID.randomUUID()),
                    cidBytes,
                    title,
                    body,
                    "/client/profile"
                );
                webPushService.sendToUser(clientId, title, body, "/client/profile");
                sent++;
            }
            if (sent > 0) {
                log.info("Sent {} morning membership due reminder(s) for {}", sent, today);
            }
        } catch (DataAccessException ex) {
            log.warn("Could not run membership reminder job: {}", ex.getMessage());
        }
        return sent;
    }

    private static UUID fromBytes(byte[] bytes) {
        ByteBuffer bb = ByteBuffer.wrap(bytes);
        return new UUID(bb.getLong(), bb.getLong());
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer buf = ByteBuffer.wrap(new byte[16]);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return buf.array();
    }
}
