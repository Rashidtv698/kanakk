package app.kanakk.tracker

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

@Entity
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String, val paise: Long, val category: Long,
    val start: Long, val dueDay: Int, val nextDay: Long, val active: Boolean = true
)

// A snapshot preserves past due amounts when a rule is edited.
@Entity(primaryKeys = ["billId", "due"], indices = [Index("expenseId", unique = true)])
data class Occurrence(
    val billId: Long, val due: Long, val label: String, val paise: Long,
    val category: Long, val status: String = "pending", val expenseId: Long? = null
)

@Entity
data class Loan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String, val lent: Boolean, val paise: Long, val day: Long,
    val note: String, val settled: Long? = null
)

val routinesMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE Bill (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            label TEXT NOT NULL, paise INTEGER NOT NULL, category INTEGER NOT NULL,
            start INTEGER NOT NULL, dueDay INTEGER NOT NULL, nextDay INTEGER NOT NULL, active INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE Occurrence (billId INTEGER NOT NULL, due INTEGER NOT NULL,
            label TEXT NOT NULL, paise INTEGER NOT NULL, category INTEGER NOT NULL, status TEXT NOT NULL,
            expenseId INTEGER, PRIMARY KEY(billId, due))""")
        db.execSQL("CREATE UNIQUE INDEX index_Occurrence_expenseId ON Occurrence(expenseId)")
        db.execSQL("""CREATE TABLE Loan (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            person TEXT NOT NULL, lent INTEGER NOT NULL, paise INTEGER NOT NULL, day INTEGER NOT NULL,
            note TEXT NOT NULL, settled INTEGER)""")
    }
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM Bill ORDER BY active DESC, nextDay, id") fun bills(): Flow<List<Bill>>
    @Query("SELECT * FROM Bill WHERE active = 1 AND nextDay <= :today") suspend fun due(today: Long): List<Bill>
    @Query("SELECT * FROM Bill WHERE id = :id") suspend fun getBill(id: Long): Bill
    @Insert suspend fun add(bill: Bill): Long
    @Update suspend fun update(bill: Bill)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun generate(row: Occurrence): Long
    @Query("SELECT * FROM Occurrence WHERE status = 'pending' ORDER BY due, billId")
    fun pending(): Flow<List<Occurrence>>
    @Query("SELECT * FROM Occurrence WHERE status != 'pending' ORDER BY due DESC LIMIT 20")
    fun recent(): Flow<List<Occurrence>>
    @Query("SELECT * FROM Occurrence WHERE billId = :id AND due = :day")
    suspend fun getOccurrence(id: Long, day: Long): Occurrence?
    @Query("SELECT MAX(due) FROM Occurrence WHERE billId = :id") suspend fun latest(id: Long): Long?
    @Update suspend fun resolve(row: Occurrence)
    @Query("""SELECT * FROM Expense WHERE day BETWEEN :start AND :end
        AND id NOT IN (SELECT expenseId FROM Occurrence WHERE expenseId IS NOT NULL)
        ORDER BY day DESC, id DESC""")
    fun available(start: Long, end: Long): Flow<List<Expense>>
    @Query("SELECT EXISTS(SELECT 1 FROM Expense WHERE id = :id)") suspend fun exists(id: Long): Boolean
    @Query("SELECT * FROM Loan ORDER BY settled IS NOT NULL, day DESC, id DESC") fun loans(): Flow<List<Loan>>
    @Insert suspend fun addLoan(loan: Loan): Long
    @Query("UPDATE Loan SET settled = :day WHERE id = :id AND (day <= :day OR :day IS NULL)")
    suspend fun settle(id: Long, day: Long?)
}

class Routines(private val db: Store) {
    private val dao = db.routines()
    val bills = dao.bills()
    val pending = dao.pending()
    val recent = dao.recent()
    val loans = dao.loans()
    fun available(month: YearMonth) = dao.available(month.days().first, month.days().last)

    suspend fun reconcile(today: LocalDate) = db.withTransaction {
        for (bill in dao.due(today.toEpochDay())) {
            var date = LocalDate.ofEpochDay(bill.nextDay)
            while (date <= today) {
                dao.generate(Occurrence(bill.id, date.toEpochDay(), bill.label, bill.paise, bill.category))
                date = monthlyDate(YearMonth.from(date).plusMonths(1), bill.dueDay)
            }
            dao.update(bill.copy(nextDay = date.toEpochDay()))
        }
    }

    suspend fun save(bill: Bill, today: LocalDate) = db.withTransaction {
        require(bill.paise > 0 && bill.label.isNotBlank())
        reconcile(today)
        var from = LocalDate.ofEpochDay(bill.start)
        if (bill.id != 0L) {
            from = maxOf(from, today)
            dao.latest(bill.id)?.let {
                from = maxOf(from, YearMonth.from(LocalDate.ofEpochDay(it)).plusMonths(1).atDay(1))
            }
        }
        val updated = bill.copy(nextDay = firstDue(from, bill.dueDay).toEpochDay())
        if (bill.id == 0L) dao.add(updated) else dao.update(updated)
        reconcile(today)
    }

    suspend fun resolve(item: Occurrence, skip: Boolean = false, existing: Long? = null) = db.withTransaction {
        val row = dao.getOccurrence(item.billId, item.due) ?: return@withTransaction
        if (row.status != "pending") return@withTransaction
        val resolved = when {
            skip -> row.copy(status = "skipped")
            existing != null -> {
                check(dao.exists(existing))
                row.copy(status = "linked", expenseId = existing)
            }
            else -> {
                val id = db.dao().insert(Expense(0, row.paise, row.category, row.due, row.label,
                    source = "recurring", sourceKey = "bill:${row.billId}:${row.due}"))
                row.copy(status = "paid", expenseId = id)
            }
        }
        dao.resolve(resolved)
    }

    suspend fun loan(item: Loan) {
        require(item.paise > 0 && item.person.isNotBlank())
        dao.addLoan(item)
    }
    suspend fun settle(id: Long, day: Long?) = dao.settle(id, day)
}
