package app.kanakk.tracker

import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth

class LedgerTest {
    @Test fun dailySpendingUsesThePurchaseDate() {
        val today = YearMonth.of(2027, 1).atDay(2)
        val ledger = Ledger(listOf(Purchase(1050, 1, today), Purchase(2000, 2, today),
            Purchase(7000, 1, today.minusDays(1))))
        assertEquals(3050L, ledger.spentOn(today))
        assertEquals(7000L, ledger.spentOn(today.minusDays(1)))
        assertEquals(0L, ledger.spentOn(today.plusDays(1)))
        assertEquals(10050L, ledger.total)
    }

    @Test fun deleteOnlySelectedShortcut() {
        val buttons = listOf("Tea", "Bus", "Tea")
        assertEquals(listOf("Bus", "Tea"), buttons.withoutButton(0))
        assertEquals(listOf("Tea", "Bus"), buttons.withoutButton(2))
        assertTrue(listOf("Tea").withoutButton(0).isEmpty())
        assertEquals(3, buttons.size)
    }

    @Test fun doubleTaps() {
        assertFalse(repeatedPreset(null, 2000))
        assertTrue(repeatedPreset(2000, 2001))
        assertTrue(repeatedPreset(2000, 3200))
        assertFalse(repeatedPreset(2000, 3201))
        assertFalse(repeatedPreset(2000, 1999))
    }
    @Test fun reorder() {
        val buttons = listOf("Tea", "Bus", "Shopping")
        assertEquals(listOf("Bus", "Shopping", "Tea"), buttons.moveButton(0,2))
        assertEquals(buttons, buttons.moveButton(0,2).moveButton(2,0))
    }
    @Test fun exactMoney() {
        assertEquals(1L, parsePaise("0.01"))
        assertEquals(2050L, parsePaise("20.5"))
        assertEquals("₹12,34,567.09", rupees(123456709))
        assertEquals("₹0", rupees(0))
        assertEquals(100000L, parsePaise(decimal(100000)))
    }
    @Test fun rejectInvalid() {
        listOf("", "0", "0.00", "-5", "1e3", "5.005", "1,00", "999999999999999999999").forEach {
            assertNull(parsePaise(it))
        }
    }
    @Test fun calendar() {
        val jan = YearMonth.of(2027, 1)
        assertEquals(jan.minusMonths(1).days().last + 1, jan.days().first)
        assertEquals(29, YearMonth.of(2028, 2).days().count())
        assertEquals(28, YearMonth.of(2027, 2).days().count())
    }
    @Test fun breakdown() {
        val day = YearMonth.of(2027, 1).atDay(1)
        val ledger = Ledger(listOf(Purchase(1000,1,day), Purchase(7000,1,day), Purchase(2000,2,day.plusDays(1))))
        assertEquals(10000L, ledger.total)
        assertEquals(8000L, ledger.categories.first().second)
        assertEquals(2, ledger.daily[day]?.size)
        assertEquals(0L, Ledger(emptyList()).total)
    }
}

