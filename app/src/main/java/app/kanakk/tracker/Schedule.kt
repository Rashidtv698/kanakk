package app.kanakk.tracker

import java.time.*

fun monthlyDate(month: YearMonth, dueDay: Int): LocalDate {
    require(dueDay in 1..31)
    return month.atDay(minOf(dueDay, month.lengthOfMonth()))
}

fun firstDue(start: LocalDate, dueDay: Int): LocalDate {
    val month = YearMonth.from(start)
    val due = monthlyDate(month, dueDay)
    return if (due < start) monthlyDate(month.plusMonths(1), dueDay) else due
}

fun nextReminder(now: ZonedDateTime, minute: Int, lastDay: Long?): ZonedDateTime {
    require(minute in 0..1439)
    val today = now.toLocalDate()
    val time = LocalTime.of(minute / 60, minute % 60)
    val target = today.atTime(time).atZone(now.zone)
    return if (target.isAfter(now) && today.toEpochDay() != lastDay) target
        else today.plusDays(1).atTime(time).atZone(now.zone)
}
