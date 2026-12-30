package app.kanakk.tracker

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Shortcut(val label: String, val category: Long, val paise: Long? = null) {
    val title get() = label + (paise?.let { " " + rupees(it) } ?: "")
    fun encode() = JSONArray().put(label).put(category).put(paise ?: 0L).toString()
}

private val orderKey = stringPreferencesKey("shortcuts")
private val shortcutKey = ActionParameters.Key<String>("shortcut")

fun Context.shortcuts(categories: List<Category>): Flow<List<Shortcut>> = preferences.data.map { settings ->
    fun category(name: String) = categories.firstOrNull { it.name == name }?.id ?: categories.first().id
    val defaults = listOf(
        Shortcut("Tea", category("Food"), 1000), Shortcut("Bus", category("Travel"), 2000),
        Shortcut("Lunch", category("Food"), 7000), Shortcut("Petrol", category("Fuel"), 10000),
        Shortcut("Shopping", category("Shopping")), Shortcut("+ Add", category("Food"))
    )
    settings[orderKey]?.let { encoded ->
        val list = JSONArray(encoded)
        List(list.length()) { i ->
            val item = JSONArray(list.getString(i))
            Shortcut(item.getString(0), item.getLong(1), item.getLong(2).takeIf { it > 0 })
        }
    } ?: defaults
}

suspend fun Context.storeShortcuts(buttons: List<Shortcut>) {
    preferences.edit { it[orderKey] = JSONArray(buttons.map { b -> b.encode() }).toString() }
    refreshWidgets(this)
}

suspend fun refreshWidgets(context: Context) {
    try { KanakkWidget().updateAll(context) }
    catch (e: CancellationException) { throw e }
    catch (_: Exception) {
        // A launcher failure must never turn a completed database write into a retry.
        android.util.Log.w("Kanakk", "Widget refresh deferred until next update")
    }
}

class KanakkReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = KanakkWidget()
}

class KanakkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository(Store.shared(context).dao())
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val buttons = context.shortcuts(repo.categories.first())
        val expenses = repo.month(month)
        val initial = buttons.first()
        val initialLedger = expenses.first()
        provideContent {
            val current by buttons.collectAsState(initial)
            val ledger by expenses.collectAsState(initialLedger)
            Column(GlanceModifier.fillMaxSize().background(Color(0xFF064E40)).padding(10.dp)) {
                val heading = month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
                Column(GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()).padding(4.dp)) {
                    Text("Today    ${rupees(ledger.spentOn(today))}",
                        style = TextStyle(color = ColorProvider(Color.White), fontWeight = FontWeight.Bold, fontSize = 19.sp))
                    Text("$heading    ${rupees(ledger.total)}",
                        style = TextStyle(color = ColorProvider(Color(0xFFB4EDCC)), fontSize = 15.sp))
                }
                if (current.isEmpty()) {
                    Text("+ Add expense", modifier = GlanceModifier.fillMaxWidth()
                        .background(Color(0xFFB4EDCC)).clickable(actionStartActivity<QuickEntryActivity>()).padding(12.dp),
                        style = TextStyle(color = ColorProvider(Color(0xFF064E40)), fontWeight = FontWeight.Bold))
                }
                current.chunked(2).forEach { pair ->
                    Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                        pair.forEach { button ->
                            val params = actionParametersOf(shortcutKey to button.encode())
                            val action = if (button.paise == null) actionStartActivity<QuickEntryActivity>(params)
                                else actionRunCallback<SavePreset>(params)
                            Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(3.dp)) {
                                Box(GlanceModifier.fillMaxSize().background(
                                    if (button.paise == null) Color(0xFFF0F7F4) else Color(0xFFB4EDCC)
                                ).clickable(action), contentAlignment = Alignment.Center) {
                                    Text(button.title, style = TextStyle(color = ColorProvider(Color(0xFF064E40)),
                                        fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class SavePreset : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = Repository(Store.shared(context).dao())
        val button = context.shortcuts(repo.categories.first()).first()
            .firstOrNull { it.encode() == parameters[shortcutKey] } ?: return
        val amount = button.paise ?: return
        val saved = repo.quick(button.label, button.category, amount, true)
        if (saved) withContext(Dispatchers.Main) {
            Toast.makeText(context, "Added ${button.title}", Toast.LENGTH_SHORT).show()
        }
        refreshWidgets(context)
    }
}

