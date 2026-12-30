package app.kanakk.tracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SpendingTest {
    private val january = YearMonth.of(2027, 1)
    private val sample = listOf(Purchase(1000, 1, january.atDay(1)), Purchase(7000, 1, january.atDay(2)),
        Purchase(2000, 2, january.atDay(3)))
    private val dec = Purchase(8000, 1, january.atDay(1).minusDays(1))

    @Test fun completedJanuaryAndDonut() {
        val ledger = Ledger(sample)
        val c = compareSpending(january, LocalDate.of(2027,2,1), ledger, Ledger(listOf(dec)))
        assertEquals(10000L, c.selected.amount)
        assertEquals(dec.date, c.previous.end)
        assertEquals(2000L, c.difference)
        assertEquals(25.0, c.percentage!!, 0.001)
        assertEquals(listOf(1L to 8000L, 2L to 2000L), ledger.categories)
        assertEquals(1L, categoryAt(ledger.categories, ledger.total, 287.0))
        assertEquals(2L, categoryAt(ledger.categories, ledger.total, 288.0))
        assertEquals(1L, categoryAt(ledger.categories, ledger.total, 360.0))
    }

    @Test fun sameDayAndEmptyPriorPeriod() {
        val c = compareSpending(january, january.atDay(2), Ledger(sample), Ledger(listOf(dec)))
        assertEquals(8000L, c.selected.amount)
        assertEquals(LocalDate.of(2026,12,2), c.previous.end)
        assertEquals(0L, c.previous.amount)
        assertNull(c.percentage)
        assertNull(categoryAt(emptyList(), 0, 0.0))
    }

    @Test fun leapDayAndDecrease() {
        for (year in 2027..2028) {
            val march = YearMonth.of(year,3)
            val end = march.atDay(1).minusDays(1)
            val c = compareSpending(march, march.atDay(31), Ledger(emptyList()),
                Ledger(listOf(Purchase(125, 2, end))))
            assertEquals(end, c.previous.end)
            assertEquals(-125L, c.difference)
            assertEquals(-100.0, c.percentage!!, 0.001)
        }
    }

    @Test fun allMonthsIncludingEmptyAndBackdatedEntries() {
        val report = YearSpend(2027, sample + dec + Purchase(123, 1, LocalDate.of(2027,12,31)))
        assertEquals(12, report.months.size)
        assertEquals(4, report.count)
        assertEquals(10123L, report.total)
        assertEquals(10000L, report.months.first().total)
        assertEquals(0L, report.months[1].total)
        assertEquals(123L, report.months.last().total)
        assertEquals(0, YearSpend(2028, sample).count)
    }
}
