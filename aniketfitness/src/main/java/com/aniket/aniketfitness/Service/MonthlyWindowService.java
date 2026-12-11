package com.aniket.aniketfitness.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** Enforces the monthly 30th–5th check-in window for measurements, photos, and reports. */
@Service
public class MonthlyWindowService {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    public boolean isWindowOpen(LocalDate today) {
        int day = today.getDayOfMonth();
        return day >= 30 || day <= 5;
    }

    public Instant[] currentCycleBounds(LocalDate today, ZoneId zone) {
        LocalDate start;
        LocalDate endExclusive;
        if (today.getDayOfMonth() >= 30) {
            start = today.withDayOfMonth(30);
            endExclusive = today.plusMonths(1).withDayOfMonth(6);
        } else if (today.getDayOfMonth() <= 5) {
            LocalDate prevMonth = today.minusMonths(1);
            start = prevMonth.lengthOfMonth() >= 30 ? prevMonth.withDayOfMonth(30) : today.withDayOfMonth(1);
            endExclusive = today.withDayOfMonth(6);
        } else {
            start = today.withDayOfMonth(1);
            endExclusive = today.plusMonths(1).withDayOfMonth(1);
        }
        return new Instant[] {
            start.atStartOfDay(zone).toInstant(),
            endExclusive.atStartOfDay(zone).toInstant()
        };
    }

    public String nextOpenDateLabel(LocalDate today) {
        LocalDate next = today.lengthOfMonth() >= 30
            ? today.withDayOfMonth(30)
            : today.plusMonths(1).withDayOfMonth(1);
        if (!today.isBefore(next)) {
            LocalDate following = today.plusMonths(1);
            next = following.lengthOfMonth() >= 30 ? following.withDayOfMonth(30) : following.plusMonths(1).withDayOfMonth(1);
        }
        return DATE_FMT.format(next);
    }
}
