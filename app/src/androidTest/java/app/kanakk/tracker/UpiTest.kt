package app.kanakk.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class UpiTest {
    @Test fun confirmOnceAndClear() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "upi-" + System.nanoTime() + ".db"
        val db = Store.open(context,file)
        try {
            val dao = db.upi()
            val repo = Repository(db.dao())
            val food = repo.categories.first().first().id
            val date = LocalDate.now()
            val source = paymentApps.keys.first()
            val msg = parseUpi(source,listOf("Paid ₹80 to Cafe"),"alert",10)!!
            val event = UpiEvent(msg.key,msg.amount,msg.merchant,System.currentTimeMillis()+10000,date.toEpochDay())
            suspend fun total() = repo.month(YearMonth.from(date)).first().total
            dao.capture(source,event)
            assertTrue(dao.pending().first().isEmpty())
            dao.change(source)
            dao.capture("other",event)
            assertTrue(dao.pending().first().isEmpty())
            repeat(2) { dao.capture(source,event) }
            assertEquals(1,dao.pending().first().size)
            assertEquals(0L,total())
            repeat(2) {
                dao.confirm(event.eventKey,8000,food,"Cafe")
                dao.capture(source,event)
            }
            assertEquals(8000L,total())
            val match = dao.matches(event.day,8000).first().single()
            dao.capture(source,event.copy(eventKey="link"))
            dao.link("link",match.id)
            dao.capture(source,event.copy(eventKey="dismiss"))
            dao.finish("dismiss","dismissed",null)
            dao.capture(source,event.copy(eventKey="dismiss"))
            assertTrue(dao.pending().first().isEmpty())
            assertEquals(8000L,total())
            dao.capture(source,event.copy(eventKey="second"))
            dao.confirm("second",8000,food,"Cafe")
            assertEquals(16000L,total())
            dao.capture(source,event.copy(eventKey="third"))
            dao.change(null)
            assertTrue(dao.pending().first().isEmpty())
            assertEquals(16000L,total())
        } finally { db.close(); context.deleteDatabase(file) }
    }
}
