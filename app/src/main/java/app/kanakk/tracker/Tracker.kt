package app.kanakk.tracker

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.YearMonth

internal val Context.preferences by preferencesDataStore("settings")
private val themeKey = stringPreferencesKey("theme")

class Tracker(app: Application) : AndroidViewModel(app) {
    private val db = Store.shared(app)
    private val repo = Repository(db.dao())
    private val prefs = app.preferences
    val theme = prefs.data.map { it[themeKey] ?: "System" }
    val categories = repo.categories
    val month = MutableStateFlow(YearMonth.now())
    @OptIn(ExperimentalCoroutinesApi::class)
    val ledger = month.flatMapLatest { selected ->
        repo.month(selected).map { selected to it }
    }
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    private fun write(action: suspend () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        error.value = null
        viewModelScope.launch {
            try {
                action()
                refreshWidgets(getApplication())
            }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error.value = "Couldn’t save changes. Please try again." }
            finally { busy.value = false }
        }
    }

    fun save(item: Purchase, done: () -> Unit) = write {
        repo.save(item)
        month.value = YearMonth.from(item.date)
        done()
    }
    fun delete(id: Long, done: () -> Unit) = write { repo.delete(id); done() }
    fun transfer(uri: android.net.Uri) = write {
        val app = getApplication<Application>()
        val count = importDaily(app, uri)
        android.widget.Toast.makeText(app, "Imported $count new expenses", android.widget.Toast.LENGTH_LONG).show()
    }

    fun setTheme(value: String) = write { prefs.edit { it[themeKey] = value } }
    fun add(name: String, done: () -> Unit) = write { repo.addCategory(name); done() }
    
}


