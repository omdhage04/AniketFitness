package com.aniket.aniketfitness;

import com.aniket.aniketfitness.Service.MembershipStatusService;
import com.aniket.aniketfitness.model.Membership;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MembershipStatusServiceTests {

    @Test
    void thirtyDayMembershipIncludesTwoOverdueGraceDays() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        Membership m = new Membership();
        m.setPlanName("Monthly Membership");
        m.setStatus(Membership.Status.ACTIVE);
        m.setStartDate(start);
        m.setEndDate(start.plusDays(30));

        // Day 30 => still normal ACTIVE
        var day30 = MembershipStatusService.evaluate(m, start.plusDays(30));
        assertTrue(day30.active());
        assertEquals("ACTIVE", day30.state());
        assertFalse(day30.inGracePeriod());
        assertEquals(0, day30.daysLeft());

        // Day 31 => Overdue Grace Day 1 of 2 (still active!)
        var day31 = MembershipStatusService.evaluate(m, start.plusDays(31));
        assertTrue(day31.active());
        assertEquals("OVERDUE_GRACE", day31.state());
        assertTrue(day31.inGracePeriod());
        assertEquals(1, day31.overdueDays());
        assertEquals(1, day31.graceDaysLeft());

        // Day 32 => Overdue Grace Day 2 of 2 (last grace day, still active!)
        var day32 = MembershipStatusService.evaluate(m, start.plusDays(32));
        assertTrue(day32.active());
        assertEquals("OVERDUE_GRACE", day32.state());
        assertTrue(day32.inGracePeriod());
        assertEquals(2, day32.overdueDays());
        assertEquals(0, day32.graceDaysLeft());

        // Day 33 => EXPIRED after 30 + 2 days
        var day33 = MembershipStatusService.evaluate(m, start.plusDays(33));
        assertFalse(day33.active());
        assertEquals("EXPIRED", day33.state());
    }

    @Test
    void delayPaymentExtendsAccessAndAddsTwoGraceDaysAfterExtension() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = start.plusDays(30);
        Membership m = new Membership();
        m.setPlanName("Monthly Membership");
        m.setStatus(Membership.Status.ACTIVE);
        m.setStartDate(start);
        m.setEndDate(end);
        m.setDelayDays(5);
        m.setDelayPaymentUntil(end.plusDays(5));
        m.setDelayNote("Promised Friday UPI");
        m.setDelayedAt(end);

        var duringDelay = MembershipStatusService.evaluate(m, end.plusDays(2));
        assertTrue(duringDelay.active());
        assertTrue(duringDelay.delayedPayment());
        assertEquals("DELAY_PAYMENT", duringDelay.state());
        assertEquals(3, duringDelay.daysLeft());
        assertEquals(5, duringDelay.delayDays());
        assertEquals("Promised Friday UPI", duringDelay.delayNote());

        var delayGrace = MembershipStatusService.evaluate(m, end.plusDays(6));
        assertTrue(delayGrace.active());
        assertTrue(delayGrace.delayedPayment());
        assertTrue(delayGrace.inGracePeriod());
        assertEquals("OVERDUE_GRACE", delayGrace.state());
        assertEquals(1, delayGrace.overdueDays());

        var afterDelayGrace = MembershipStatusService.evaluate(m, end.plusDays(8));
        assertFalse(afterDelayGrace.active());
        assertEquals("EXPIRED", afterDelayGrace.state());
    }

    @Test
    void buildsWorkoutCategoryFromEquipmentAndMuscleGroup() {
        assertEquals("Dumbbell Chest", MembershipStatusService.buildWorkoutCategory("Dumbbell", "Chest"));
        assertEquals("Barbell Back", MembershipStatusService.buildWorkoutCategory("Barbell", "Back"));
        assertEquals("Chest", MembershipStatusService.buildWorkoutCategory("", "Chest"));
        assertEquals("Cardio", MembershipStatusService.buildWorkoutCategory(null, "Cardio"));
        assertEquals("General", MembershipStatusService.buildWorkoutCategory("", ""));
    }
}
