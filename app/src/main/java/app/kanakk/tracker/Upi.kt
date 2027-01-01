package app.kanakk.tracker

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

@Entity
data class UpiConfig(@PrimaryKey val id: Int = 1, val source: String, val since: Long)

@Entity
data class UpiEvent(
    @PrimaryKey val eventKey: String, val paise: Long, val merchant: String,
    val posted: Long, val day: Long, val status: String = "pending", val expenseId: Long? = null
)

val upiMigration = object : Migration(2,3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE UpiConfig (id INTEGER NOT NULL PRIMARY KEY, source TEXT NOT NULL, since INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE UpiEvent (eventKey TEXT NOT NULL PRIMARY KEY, paise INTEGER NOT NULL, merchant TEXT NOT NULL, posted INTEGER NOT NULL, day INTEGER NOT NULL, status TEXT NOT NULL, expenseId INTEGER)")
    }
}

@Dao
interface UpiDao {
    @Query("SELECT * FROM UpiConfig WHERE id=1") fun setting(): Flow<UpiConfig?>
    @Query("SELECT * FROM UpiConfig WHERE id=1") suspend fun config(): UpiConfig?
    @Query("DELETE FROM UpiConfig") suspend fun reset()
    @Insert suspend fun enable(config: UpiConfig)
    @Query("DELETE FROM UpiEvent WHERE status='pending'") suspend fun clearPending()
    @Transaction suspend fun change(source: String?) {
        require(source == null || source in paymentApps)
        reset()
        clearPending()
        if(source != null) enable(UpiConfig(source = source,since = System.currentTimeMillis()))
    }

    @Query("SELECT * FROM UpiEvent WHERE status='pending' ORDER BY posted DESC")
    fun pending(): Flow<List<UpiEvent>>
    @Query("SELECT * FROM UpiEvent WHERE eventKey=:key AND status='pending'")
    suspend fun lookup(key: String): UpiEvent?
    @Query("SELECT * FROM Expense WHERE day=:day AND paise=:amount ORDER BY created DESC")
    fun matches(day: Long, amount: Long): Flow<List<Expense>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun offer(event: UpiEvent): Long
    @Transaction suspend fun capture(source: String,event: UpiEvent) {
        val active = config() ?: return
        if(active.source == source && event.posted >= active.since && event.paise > 0) offer(event)
    }
    @Query("UPDATE UpiEvent SET status=:state,expenseId=:id,merchant='',paise=0 WHERE eventKey=:key AND status='pending'")
    suspend fun finish(key: String,state: String,id: Long?): Int
    @Query("SELECT * FROM Expense WHERE id=:id") suspend fun existing(id: Long): Expense?
    @Insert suspend fun add(row: Expense): Long

    @Transaction suspend fun link(key: String,id: Long) {
        val event = lookup(key) ?: return
        val row = existing(id)
        check(row != null && row.day == event.day && row.paise == event.paise)
        finish(key,"linked",id)
    }
    @Transaction suspend fun confirm(key: String,amount: Long,category: Long,note: String) {
        val event = lookup(key) ?: return
        require(amount > 0)
        val id = add(Expense(0,amount,category,event.day,note.trim().take(200),
            source = "upi",sourceKey = "upi:" + key))
        check(finish(key,"confirmed",id) == 1)
    }
}

class UpiListener : NotificationListenerService() {
    private val jobs = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun onDestroy() {
        jobs.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val source = sbn.packageName
        if(source !in paymentApps || sbn.user != android.os.Process.myUserHandle()) return
        jobs.launch {
            try {
                val dao = Store.shared(applicationContext).upi()
                val config = dao.config() ?: return@launch
                if(config.source != source || sbn.postTime < config.since) return@launch
                val n = sbn.notification
                if(n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return@launch
                val fields = listOf(Notification.EXTRA_TITLE,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT)
                    .mapNotNull { n.extras.getCharSequence(it)?.toString()?.trim() }
                val parsed = parseUpi(source,fields,sbn.key,n.`when`.takeIf { it > 0 } ?: sbn.postTime) ?: return@launch
                val day = Instant.ofEpochMilli(sbn.postTime).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                dao.capture(source,UpiEvent(parsed.key,parsed.amount,parsed.merchant,sbn.postTime,day))
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) {
                // Ignore malformed alerts without logging notification data.
            }
        }
    }
}
