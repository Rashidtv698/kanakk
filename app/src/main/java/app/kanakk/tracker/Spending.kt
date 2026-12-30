package app.kanakk.tracker

import java.time.LocalDate
import java.time.YearMonth

data class PeriodSpend(val start: LocalDate, val end: LocalDate, val amount: Long)
data class Comparison(val selected: PeriodSpend, val previous: PeriodSpend) {
    val difference = selected.amount - previous.amount
    val percentage = if (previous.amount == 0L) null else 100.0 * difference / previous.amount
}

fun compareSpending(month: YearMonth, today: LocalDate, current: Ledger, previous: Ledger): Comparison {
    fun period(target: YearMonth, ledger: Ledger): PeriodSpend {
        val end = if (month == YearMonth.from(today))
            target.atDay(minOf(today.dayOfMonth, target.lengthOfMonth()))
        else target.atEndOfMonth()
        val start = target.atDay(1)
        return PeriodSpend(start, end, ledger.entries.sumOf { if (it.date in start..end) it.paise else 0L })
    }
    return Comparison(period(month, current), period(month.minusMonths(1), previous))
}

data class MonthSpend(val month: YearMonth, val total: Long, val count: Int)
class YearSpend(val year: Int, entries: List<Purchase>) {
    val months: List<MonthSpend>
    val total: Long
    val count: Int
    init {
        val amounts = LongArray(12)
        val counts = IntArray(12)
        entries.forEach {
            if (it.date.year == year) {
                val index = it.date.monthValue - 1
                amounts[index] += it.paise
                counts[index]++
            }
        }
        months = List(12) { MonthSpend(YearMonth.of(year, it + 1), amounts[it], counts[it]) }
        total = amounts.sum()
        count = counts.sum()
    }
}

// Angle starts at 12 o'clock and increases clockwise.
fun categoryAt(parts: List<Pair<Long, Long>>, total: Long, angle: Double): Long? {
    if (total <= 0L || angle !in 0.0..360.0) return null
    val target = (angle % 360.0) / 360.0 * total
    var sum = 0L
    for ((id, amount) in parts) {
        sum += amount
        if (target < sum) return id
    }
    return null
}
