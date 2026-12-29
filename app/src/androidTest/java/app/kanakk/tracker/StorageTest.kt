package app.kanakk.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class StorageTest {
    @Test fun restartEditDelete() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${System.nanoTime()}.db"
        val jan = YearMonth.of(2027, 1)
        var db = Store.open(context, name)
        try {
            var repo = Repository(db.dao())
            val category = repo.categories.first().first().id
            val preset = Expense(0, 1000, category, jan.atDay(1).toEpochDay(), "Tea", 10000, "widget:tea")
            assertEquals(true, db.dao().preset(preset))
            assertEquals(false, db.dao().preset(preset.copy(created = 10100)))
            val fromWidget = repo.month(jan).first()
            assertEquals(1000L, fromWidget.total)
            repo.delete(fromWidget.entries.single().id)
            val tea = repo.save(Purchase(1000, category, jan.atDay(1)))
            val bus = Purchase(2000, category, jan.atEndOfMonth())
            val id = repo.save(bus)
            db.close()
            db = Store.open(context, name)
            repo = Repository(db.dao())
            assertEquals(3000L, repo.month(jan).first().total)
            repo.save(bus.copy(id = id, paise = 2500))
            repo.delete(tea)
            assertEquals(2500L, repo.month(jan).first().total)
            repo.save(bus.copy(id = id, date = jan.atDay(1).minusDays(1)))
            assertEquals(0L, repo.month(jan).first().total)
            assertEquals(2000L, repo.month(jan.minusMonths(1)).first().total)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}

