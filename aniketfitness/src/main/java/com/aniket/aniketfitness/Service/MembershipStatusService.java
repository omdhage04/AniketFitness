package com.aniket.aniketfitness.Service;

import com.aniket.aniketfitness.model.Membership;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Single source of truth for membership lifecycle:
 * - Standard active period (start_date .. end_date)
 * - Optional admin-granted Delay Payment extension (delay_payment_until)
 * - Built-in 2-day overdue grace period past the effective end date (30 + 2 days)
 */
public final class MembershipStatusService {

    public static final int GRACE_DAYS = 2;

    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private MembershipStatusService() { }

    public record Snapshot(
        boolean active,
        String state, // ACTIVE | DELAY_PAYMENT | OVERDUE_GRACE | EXPIRED | INACTIVE
        String planName,
        long daysLeft,
        boolean inGracePeriod,
        int overdueDays,
        int graceDaysLeft,
        boolean delayedPayment,
        int delayDays,
        String delayNote,
        LocalDate endDate,
        LocalDate effectiveEndDate,
        LocalDate graceEndDate,
        LocalDate lastPaidAt,
        String badge,
        String validUntilLabel
    ) {
        public Map<String, Object> toClientMap() {
            Map<String, Object> map = new HashMap<>();
            map.put("active", active);
            map.put("state", state);
            map.put("planName", planName);
            map.put("badge", badge);
            map.put("daysLeft", active ? daysLeft : null);
            map.put("inGracePeriod", inGracePeriod);
            map.put("overdueDays", overdueDays);
            map.put("graceDays", GRACE_DAYS);
            map.put("graceDaysLeft", graceDaysLeft);
            map.put("delayedPayment", delayedPayment);
            map.put("delayDays", delayDays);
            map.put("delayNote", delayNote != null ? delayNote : "");
            map.put("endDateLabel", effectiveEndDate != null ? FULL_DATE.format(effectiveEndDate) : null);
            map.put("baseEndDateLabel", endDate != null ? FULL_DATE.format(endDate) : null);
            map.put("graceEndDateLabel", graceEndDate != null ? FULL_DATE.format(graceEndDate) : null);
            map.put("delayUntilLabel", delayedPayment && effectiveEndDate != null ? FULL_DATE.format(effectiveEndDate) : null);
            map.put("lastPaidLabel", lastPaidAt != null ? FULL_DATE.format(lastPaidAt) : "No payment");
            map.put("validUntilLabel", validUntilLabel);
            return map;
        }

        public Map<String, Object> toTrainerDetailMap() {
            Map<String, Object> map = new HashMap<>();
            map.put("active", active);
            map.put("state", state);
            map.put("planName", planName);
            map.put("badge", badge);
            map.put("validUntil", effectiveEndDate != null ? SHORT_DATE.format(effectiveEndDate) : "—");
            map.put("graceEndDate", graceEndDate != null ? SHORT_DATE.format(graceEndDate) : "—");
            map.put("daysLeft", Math.max(0, daysLeft));
            map.put("inGracePeriod", inGracePeriod);
            map.put("overdueDays", overdueDays);
            map.put("graceDays", GRACE_DAYS);
            map.put("graceDaysLeft", graceDaysLeft);
            map.put("delayedPayment", delayedPayment);
            map.put("delayDays", delayDays);
            map.put("delayNote", delayNote != null ? delayNote : "");
            map.put("delayUntil", delayedPayment && effectiveEndDate != null ? SHORT_DATE.format(effectiveEndDate) : "");
            return map;
        }
    }

    public static Snapshot evaluate(Membership m, LocalDate today) {
        if (m == null || m.getEndDate() == null || m.getStatus() == Membership.Status.INACTIVE) {
            return new Snapshot(
                false,
                "INACTIVE",
                "No Active Plan",
                0,
                false,
                0,
                0,
                false,
                0,
                "",
                m != null ? m.getEndDate() : null,
                null,
                null,
                m != null ? m.getLastPaidAt() : null,
                "Inactive",
                "Contact your coach to activate"
            );
        }

        String plan = (m.getPlanName() != null && !m.getPlanName().isBlank())
            ? m.getPlanName()
            : "Monthly Membership";
        LocalDate baseEnd = m.getEndDate();
        LocalDate delayUntil = m.getDelayPaymentUntil();
        boolean hasDelay = delayUntil != null && m.getDelayDays() != null && m.getDelayDays() > 0 && delayUntil.isAfter(baseEnd);
        LocalDate effectiveEnd = hasDelay ? delayUntil : baseEnd;
        LocalDate graceEnd = effectiveEnd.plusDays(GRACE_DAYS);
        int delayDays = hasDelay ? m.getDelayDays() : 0;
        String delayNote = (hasDelay && m.getDelayNote() != null) ? m.getDelayNote() : "";

        // Past the 2-day overdue grace period => fully expired
        if (m.getStatus() == Membership.Status.EXPIRED || today.isAfter(graceEnd)) {
            return new Snapshot(
                false,
                "EXPIRED",
                plan,
                0,
                false,
                0,
                0,
                false,
                0,
                "",
                baseEnd,
                effectiveEnd,
                graceEnd,
                m.getLastPaidAt(),
                "Expired",
                "Expired on " + FULL_DATE.format(graceEnd) + " — renew to reactivate"
            );
        }

        // Within the 2 overdue grace days after effectiveEnd
        if (today.isAfter(effectiveEnd)) {
            int overdueDays = (int) ChronoUnit.DAYS.between(effectiveEnd, today);
            int graceDaysLeft = (int) ChronoUnit.DAYS.between(today, graceEnd);
            String badge = hasDelay
                ? "Delay Payment · Overdue " + overdueDays + "/" + GRACE_DAYS
                : "Overdue · Day " + overdueDays + "/" + GRACE_DAYS;
            String label = hasDelay
                ? "Delay Payment overdue (Grace day " + overdueDays + " of " + GRACE_DAYS + ") — expires after " + FULL_DATE.format(graceEnd)
                : "Overdue (Grace day " + overdueDays + " of " + GRACE_DAYS + ") — expires after " + FULL_DATE.format(graceEnd);
            return new Snapshot(
                true,
                "OVERDUE_GRACE",
                plan,
                0,
                true,
                overdueDays,
                graceDaysLeft,
                hasDelay,
                delayDays,
                delayNote,
                baseEnd,
                effectiveEnd,
                graceEnd,
                m.getLastPaidAt(),
                badge,
                label
            );
        }

        long daysLeft = ChronoUnit.DAYS.between(today, effectiveEnd);

        // Active via admin-granted Delay Payment extension
        if (hasDelay) {
            String badge = "Delay Payment · " + daysLeft + "d left";
            String label = "Delay Payment extended by " + delayDays + " day" + (delayDays == 1 ? "" : "s")
                + " until " + FULL_DATE.format(effectiveEnd) + " (+" + GRACE_DAYS + "d grace)";
            return new Snapshot(
                true,
                "DELAY_PAYMENT",
                plan,
                daysLeft,
                false,
                0,
                GRACE_DAYS,
                true,
                delayDays,
                delayNote,
                baseEnd,
                effectiveEnd,
                graceEnd,
                m.getLastPaidAt(),
                badge,
                label
            );
        }

        // Normal active membership
        String badge = "Active · " + daysLeft + "d left";
        String label = "Valid until " + FULL_DATE.format(effectiveEnd)
            + " (+" + GRACE_DAYS + "d overdue grace until " + SHORT_DATE.format(graceEnd) + ")";
        return new Snapshot(
            true,
            "ACTIVE",
            plan,
            daysLeft,
            false,
            0,
            GRACE_DAYS,
            false,
            0,
            "",
            baseEnd,
            effectiveEnd,
            graceEnd,
            m.getLastPaidAt(),
            badge,
            label
        );
    }

    public static String buildWorkoutCategory(String equipment, String muscleGroup) {
        String eq = equipment == null ? "" : equipment.trim();
        String mg = muscleGroup == null ? "" : muscleGroup.trim();
        if (!eq.isEmpty() && !mg.isEmpty()) {
            if (mg.toLowerCase(Locale.ROOT).contains(eq.toLowerCase(Locale.ROOT))) {
                return mg;
            }
            return eq + " " + mg;
        }
        return !mg.isEmpty() ? mg : (!eq.isEmpty() ? eq : "General");
    }
}
