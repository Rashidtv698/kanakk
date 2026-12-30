package app.kanakk.tracker

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ScheduleTest {
    @Test fun endOfMonthDoesNotDrift() {
        assertEquals(LocalDate.of(2027,2,28), monthlyDate(YearMonth.of(2027,2),31))
        assertEquals(LocalDate.of(2028,2,29), monthlyDate(YearMonth.of(2028,2),31))
        assertEquals(LocalDate.of(2028,3,31), monthlyDate(YearMonth.of(2028,3),31))
        assertEquals(LocalDate.of(2027,1,5), firstDue(LocalDate.of(2026,12,6),5))
    }
    @Test fun reminderUsesLocalTimeAndDoesNotRepeat() {
        val now = ZonedDateTime.of(2026,12,31,20,59,0,0,ZoneId.of("Asia/Kolkata"))
        val tonight = now.plusMinutes(1)
        assertEquals(tonight, nextReminder(now,1260,null))
        assertEquals(tonight.plusDays(1), nextReminder(tonight,1260,null))
        assertEquals(tonight.plusDays(1), nextReminder(now,1260,now.toLocalDate().toEpochDay()))
    }
    @Test fun localHourSurvivesClockChange() {
        val now = ZonedDateTime.of(2027,3,13,22,0,0,0,ZoneId.of("America/New_York"))
        val target = nextReminder(now,1260,null)
        assertEquals(21, target.hour)
        assertEquals(14, target.dayOfMonth)
    }
}
