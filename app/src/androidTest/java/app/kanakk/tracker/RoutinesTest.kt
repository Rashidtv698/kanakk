package app.kanakk.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.*

@RunWith(AndroidJUnit4::class)
class RoutinesTest {
    @Test fun missedPaymentsAndLoans() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "routines-${System.nanoTime()}.db"
        val db = Store.open(context, name)
        try {
            val repo = Repository(db.dao())
            val routines = Routines(db)
            val category = repo.categories.first().first().id
            val today = LocalDate.of(2027,3,31)
            val start = LocalDate.of(2027,1,31).toEpochDay()
            val jan = YearMonth.of(2027,1)
            routines.save(Bill(0,"Rent",250000,category,start,31,start), today)
            routines.reconcile(today)
            val due = routines.pending.first()
            assertEquals(listOf(31,28,31), due.map { LocalDate.ofEpochDay(it.due).dayOfMonth })
            assertEquals(0L, repo.month(jan).first().total)
            routines.resolve(due[0])
            routines.resolve(due[0])
            assertEquals(250000L, repo.month(jan).first().total)
            routines.resolve(due[1], skip = true)
            assertEquals(0L, repo.month(jan.plusMonths(1)).first().total)
            val id = repo.save(Purchase(250000,category,today))
            routines.resolve(due[2], existing = id)
            assertEquals(250000L, repo.month(jan.plusMonths(2)).first().total)
            assertTrue(routines.pending.first().isEmpty())
            repo.delete(id)
            assertEquals(1, routines.pending.first().size)
            val rule = routines.bills.first().single()
            routines.save(rule.copy(active = false), today)
            routines.reconcile(today.plusMonths(2))
            routines.save(rule.copy(paise = 500000), today.plusMonths(2))
            assertEquals(listOf(250000L, 500000L), routines.pending.first().map { it.paise })
            routines.loan(Loan(0,"Sample",true,50000,start,""))
            val loan = routines.loans.first().single()
            assertNull(loan.settled)
            routines.settle(loan.id,start)
            assertEquals(start, routines.loans.first().single().settled)
            assertEquals(250000L, repo.month(jan).first().total)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
