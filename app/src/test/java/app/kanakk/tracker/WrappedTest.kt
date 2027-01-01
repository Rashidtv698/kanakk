package app.kanakk.tracker

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WrappedTest {
    private val jan = LocalDate.of(2027,1,1)

    @Test fun tiedHighlightsMatchHistory() {
        val rows = listOf(
            Purchase(5001,1,jan,"Tea",1),
            Purchase(5001,2,jan.plusMonths(2),"Bus",2),
            Purchase(99999,2,jan.minusDays(1)),
            Purchase(99999,2,jan.plusYears(1))
        )
        val year = YearSpend(2027,rows)
        assertEquals(Ledger(rows.take(2)).total, year.total)
        assertEquals(2,year.activeDays)
        assertEquals(setOf(1L,2L),year.leaders.map { it.first }.toSet())
        assertEquals(listOf(1,3),year.peakMonths.map { it.month.monthValue })
        assertEquals(listOf("Bus","Tea"),year.largest.map { it.note })
        assertEquals(year.total,year.months.sumOf { it.total })
        assertEquals(year.total,year.categoryTotals.sumOf { it.second })
    }
    @Test fun rankingUsesTotalsAndRecalculates() {
        val rows = listOf(Purchase(2000,1,jan),Purchase(2100,1,jan),Purchase(4000,2,jan.plusMonths(1)))
        val year = YearSpend(2027,rows)
        assertEquals(4100L,year.leaders.single().second)
        assertEquals(1,year.peakMonths.single().month.monthValue)
        assertEquals(2L,year.largest.single().category)
        assertEquals(2L,YearSpend(2027,rows.drop(1)).leaders.single().first)
    }
    @Test fun noHighlightsForEmptyYear() {
        val year = YearSpend(2026,listOf(Purchase(100,1,jan)))
        assertTrue(year.largest.isEmpty() && year.peakMonths.isEmpty() && year.leaders.isEmpty())
        assertEquals(0L,year.total)
    }
}
