package app.kanakk.tracker

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// Snapshot from the owner's debuggable Kanakk Daily installation.
// Never replace the current Room files. Read a temporary copy, including its WAL.
internal suspend fun importDaily(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
    val dir = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "daily").toFile()
    try {
        val allowed = setOf("kanakk.db", "kanakk.db-wal", "kanakk.db-journal")
        ZipInputStream(requireNotNull(context.contentResolver.openInputStream(uri))).use { zip ->
            var remaining = 64L * 1024 * 1024
            val buffer = ByteArray(16384)
            var count = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++count <= 4)
                if (entry.isDirectory) continue
                val name = entry.name.removePrefix("./")
                require(name in allowed)
                val file = File(dir, name)
                require(file.createNewFile())
                file.outputStream().use { out ->
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        remaining -= n
                        require(remaining >= 0)
                        out.write(buffer, 0, n)
                    }
                }
            }
        }
        val file = File(dir, "kanakk.db")
        require(file.length() > 0)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            importRows(Store.shared(context), old)
        }
    } finally {
        dir.deleteRecursively()
    }
}

internal suspend fun importRows(store: Store, old: SQLiteDatabase): Int {
    require(old.version == 1 && old.isDatabaseIntegrityOk)
    return store.withTransaction {
        val dao = store.dao()
        val categories = dao.categories().first().associate { it.name to it.id }.toMutableMap()
        val ids = mutableMapOf<Long, Long>()
        old.rawQuery("SELECT id, name, color FROM Category", null).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1)
                require(name.isNotBlank() && name.length <= 100)
                ids[c.getLong(0)] = categories.getOrPut(name) {
                    dao.addCategory(Category(name = name, color = c.getLong(2)))
                }
            }
        }
        var imported = 0
        old.rawQuery("SELECT id, paise, category, day, note, created FROM Expense ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                val stamp = c.getLong(5)
                val key = "daily:${c.getLong(0)}:$stamp"
                if (dao.hasSourceKey(key)) continue
                val amount = c.getLong(1)
                require(amount in 1L..999999999999L)
                val day = LocalDate.ofEpochDay(c.getLong(3))
                dao.insert(Expense(0, amount, ids.getValue(c.getLong(2)), day.toEpochDay(),
                    c.getString(4), stamp, source = "daily", sourceKey = key))
                imported++
            }
        }
        imported
    }
}
