package app.kanakk.tracker

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

@Entity(indices = [Index("name", unique = true)])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val color: Long, val archived: Boolean = false
)

@Entity(
    foreignKeys = [ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["category"])],
    indices = [Index("day"), Index("category"), Index("sourceKey", unique = true)]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val paise: Long, val category: Long, val day: Long, val note: String,
    val created: Long = System.currentTimeMillis(),
    val source: String = "manual", val sourceKey: String? = null
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM Category ORDER BY id")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM Expense WHERE day BETWEEN :start AND :end ORDER BY day DESC, created DESC, id DESC")
    fun entries(start: Long, end: Long): Flow<List<Expense>>

    @Query("SELECT MAX(created) FROM Expense WHERE source = :source")
    suspend fun lastPreset(source: String): Long?

    @Transaction
    suspend fun preset(row: Expense): Boolean {
        val previous = lastPreset(row.source)
        if (repeatedPreset(previous, row.created)) return false
        insert(row)
        return true
    }

    @Query("SELECT EXISTS(SELECT 1 FROM Expense WHERE sourceKey = :key)")
    suspend fun hasSourceKey(key: String): Boolean

    @Insert suspend fun insert(expense: Expense): Long
    @Insert suspend fun addCategory(category: Category): Long

    @Query("UPDATE Expense SET paise=:amount, category=:category, day=:day, note=:note WHERE id=:id")
    suspend fun update(id: Long, amount: Long, category: Long, day: Long, note: String): Int

    @Query("DELETE FROM Expense WHERE id=:id")
    suspend fun removeExpense(id: Long): Int

    @Query("UPDATE Occurrence SET expenseId = NULL, status = 'pending' WHERE expenseId = :id")
    suspend fun unlink(id: Long)

    @Transaction
    suspend fun remove(id: Long): Int {
        unlink(id)
        return removeExpense(id)
    }
}

// Version 2 already has the target schema. Skip the retired review tables entirely.
private val fromVersionTwo = object : Migration(2, 4) {
    override fun migrate(db: SupportSQLiteDatabase) = Unit
}

// Confirmed purchases are independent Expense rows. Remove only the old inbox and preferences.
private val fromVersionThree = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS UpiEvent")
        db.execSQL("DROP TABLE IF EXISTS UpiConfig")
    }
}

@Database(entities = [Category::class, Expense::class, Bill::class, Occurrence::class, Loan::class], version = 4)
abstract class Store : RoomDatabase() {
    abstract fun dao(): ExpenseDao
    abstract fun routines(): RoutineDao
    companion object {
        @Volatile private var instance: Store? = null

        fun shared(context: Context): Store = instance ?: synchronized(this) {
            instance ?: open(context.applicationContext).also { instance = it }
        }

        fun open(context: Context, name: String = "kanakk.db") =
            Room.databaseBuilder(context, Store::class.java, name)
                .addMigrations(routinesMigration, fromVersionTwo, fromVersionThree)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        mapOf("Food" to 0xFFE08348, "Travel" to 0xFF4389DE,
                            "Fuel" to 0xFF9780DB, "Shopping" to 0xFFD96082,
                            "Recharge" to 0xFF3675A8, "Bills" to 0xFF15998C, "Other" to 0xFF859488
                        ).forEach { (name, color) ->
                            db.execSQL("INSERT INTO Category(name,color,archived) VALUES(?,?,0)", arrayOf(name,color))
                        }
                    }
                }).build()
    }
}

class Repository(private val dao: ExpenseDao) {
    val categories = dao.categories()
    fun month(month: YearMonth) = dao.entries(month.days().first, month.days().last).map { rows ->
        Ledger(rows.map { Purchase(it.paise, it.category, LocalDate.ofEpochDay(it.day), it.note, it.id, it.created) })
    }
    suspend fun quick(label: String, category: Long, paise: Long, preset: Boolean): Boolean {
        require(paise > 0)
        val row = Expense(0, paise, category, LocalDate.now().toEpochDay(), label,
            source = if (preset) "widget:$category:$label:$paise" else "widget")
        if (preset) return dao.preset(row)
        dao.insert(row)
        return true
    }
    suspend fun save(item: Purchase): Long {
        val day = item.date.toEpochDay()
        if (item.id == 0L) return dao.insert(Expense(0, item.paise, item.category, day, item.note))
        check(dao.update(item.id, item.paise, item.category, day, item.note) == 1)
        return item.id
    }
    suspend fun delete(id: Long) = check(dao.remove(id) == 1)
    suspend fun addCategory(name: String) = dao.addCategory(Category(name = name, color = 0xFF649A59))
}
