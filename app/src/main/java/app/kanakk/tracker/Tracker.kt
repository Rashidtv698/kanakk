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
internal val themeKey = stringPreferencesKey("theme")

private val voiceKey = booleanPreferencesKey("voiceEnabled")
internal fun Context.voicePreference() = preferences.data.map { it[voiceKey] ?: true }.distinctUntilChanged()

class Tracker(app: Application) : AndroidViewModel(app) {
    private val db = Store.shared(app)
    val routines = Routines(db)
    private val repo = Repository(db.dao())
    private val prefs = app.preferences
    val voiceEnabled = app.voicePreference()
    fun setVoiceEnabled(value: Boolean) = write { prefs.edit { it[voiceKey] = value } }
    val theme = prefs.data.map { it[themeKey] ?: "System" }
    val categories = repo.categories
    val month = MutableStateFlow(YearMonth.now())
    @OptIn(ExperimentalCoroutinesApi::class)
    val ledger = month.flatMapLatest { selected ->
        repo.month(selected).map { selected to it }
    }
    fun previousMonth(selected: YearMonth) = repo.month(selected.minusMonths(1))
    fun yearReport(year: Int) = db.dao().entries(
        YearMonth.of(year, 1).days().first, YearMonth.of(year, 12).days().last
    ).map { rows ->
        YearSpend(year, rows.map { Purchase(it.paise, it.category, java.time.LocalDate.ofEpochDay(it.day), it.note, it.id, it.created) })
    }.flowOn(Dispatchers.Default)

    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    internal fun write(afterRefresh: () -> Unit = {}, action: suspend () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        error.value = null
        viewModelScope.launch {
            try {
                action()
                // Closing QuickEntryActivity clears this scope, so request the refresh first.
                refreshWidgets(getApplication())
                afterRefresh()
            }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error.value = "Couldn’t save changes. Please try again." }
            finally { busy.value = false }
        }
    }

    fun save(item: Purchase, done: () -> Unit) = write(afterRefresh = done) {
        repo.save(item)
        month.value = YearMonth.from(item.date)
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
