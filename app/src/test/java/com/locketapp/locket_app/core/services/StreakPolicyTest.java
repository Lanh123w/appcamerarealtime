package com.locketapp.locket_app.core.services;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class StreakPolicyTest {
    @Test public void firstExchangeCountsOnceAndNextDayCountsOnlyAfterBoth() {
        StreakPolicy.Result first = StreakPolicy.onMessage(0, false, null, "2026-12-30", null, "a", "b");
        assertEquals(0, first.count);
        StreakPolicy.Result second = StreakPolicy.onMessage(first.count, first.active, "2026-12-30", "2026-12-30", first.participants, "b", "a");
        assertEquals(1, second.count); assertTrue(second.active);
        StreakPolicy.Result duplicate = StreakPolicy.onMessage(second.count, second.active, "2026-12-30", "2026-12-30", second.participants, "a", "b");
        assertEquals(1, duplicate.count);
        StreakPolicy.Result next = StreakPolicy.onMessage(duplicate.count, true, "2026-12-30", "2026-12-31", duplicate.participants, "a", "b");
        assertEquals(1, next.count);
        assertEquals(2, StreakPolicy.onMessage(next.count, next.active, "2026-12-31", "2026-12-31", next.participants, "b", "a").count);
    }
    @Test public void missedDayPreservesCountForRelight() {
        StreakPolicy.Result result = StreakPolicy.onMessage(8, true, "2026-12-31", "2027-01-01", Collections.singletonList("a"), "b", "a");
        assertTrue(result.expired); assertFalse(result.active); assertEquals(8, result.count);
        assertTrue(StreakPolicy.onMessage(8, true, "2026-12-30", "2027-01-01", Arrays.asList("a", "b"), "a", "b").expired);
    }
    @Test public void transactionRetryOrderDoesNotDoubleCount() {
        for (String first : Arrays.asList("a", "b")) {
            String other = first.equals("a") ? "b" : "a";
            StreakPolicy.Result a = StreakPolicy.onMessage(4, true, "2026-12-30", "2026-12-31", Arrays.asList("a", "b"), first, other);
            StreakPolicy.Result b = StreakPolicy.onMessage(a.count, a.active, "2026-12-31", "2026-12-31", a.participants, other, first);
            StreakPolicy.Result retry = StreakPolicy.onMessage(b.count, b.active, "2026-12-31", "2026-12-31", b.participants, other, first);
            assertEquals(5, retry.count);
        }
    }
    @Test public void fiveRelightsPerCalendarMonthAndNoRelightWhenActive() {
        assertEquals(4, StreakPolicy.remainingAfterRelight(true, 8, false, "2027-01", 0, "2027-01"));
        assertEquals(0, StreakPolicy.remainingAfterRelight(true, 8, false, "2027-01", 4, "2027-01"));
        assertEquals(4, StreakPolicy.remainingAfterRelight(true, 8, false, "2027-01", 5, "2027-02"));
        try { StreakPolicy.remainingAfterRelight(true, 8, false, "2027-01", 5, "2027-01"); fail(); } catch (IllegalStateException expected) { }
        try { StreakPolicy.remainingAfterRelight(true, 8, true, "2027-01", 0, "2027-01"); fail(); } catch (IllegalStateException expected) { }
    }
    @Test(expected = IllegalArgumentException.class) public void rejectsDeviceClockMovingBackwards() {
        StreakPolicy.onMessage(2, true, "2027-01-01", "2026-12-31", Arrays.asList("a", "b"), "a", "b");
    }
}
