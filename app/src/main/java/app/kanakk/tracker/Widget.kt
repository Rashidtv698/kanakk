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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.SizeMode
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
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository(Store.shared(context).dao())
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val categories = repo.categories.first()
        val buttons = context.shortcuts(categories)
        val theme = context.preferences.data.first()[stringPreferencesKey("theme")]
        val dark = theme == "Dark" || (theme != "Light" && context.resources.configuration.uiMode and 48 == 32)
        val scene = Hills.header(dark)
        val expenses = repo.month(month)
        val initial = buttons.first()
        val initialLedger = expenses.first()
        provideContent {
            val current by buttons.collectAsState(initial)
            val ledger by expenses.collectAsState(initialLedger)
            val size = LocalSize.current
            val small = size.height < 290.dp
            val narrow = size.width < 280.dp
            val header = if(small) 80.dp else if(size.height < 345.dp) 105.dp else 134.dp
            val white = ColorProvider(Color.White)
            val ink = ColorProvider(Ink)
            val open = actionStartActivity<MainActivity>()
            Column(GlanceModifier.fillMaxSize().cornerRadius(22.dp).background(if(dark) Color(0xFF062C26) else Pine)) {
                Box(GlanceModifier.fillMaxWidth().height(header).clickable(open)) {
                    Image(ImageProvider(scene),null,GlanceModifier.fillMaxSize(),contentScale = ContentScale.FillBounds)
                    Column(GlanceModifier.fillMaxSize().padding(horizontal = 14.dp,vertical = if(small) 4.dp else 10.dp)) {
                        Row(GlanceModifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                            Image(ImageProvider(R.drawable.leaf_mark),null,GlanceModifier.size(if(small) 21.dp else 26.dp))
                            Text(" Kanakk",GlanceModifier.defaultWeight(),style = TextStyle(color = white,fontSize = if(small) 16.sp else 21.sp,fontWeight = FontWeight.Bold))
                            Text("↗",style = TextStyle(color = white,fontSize = 19.sp,fontWeight = FontWeight.Bold))
                        }
                        Spacer(GlanceModifier.height(if(small) 2.dp else 9.dp))
                        Row(GlanceModifier.fillMaxWidth()) {
                            val heading = month.format(DateTimeFormatter.ofPattern(if(narrow) "MMM" else "MMMM",Locale.ENGLISH))
                            listOf("Today" to ledger.spentOn(today), heading to ledger.total).forEachIndexed { index, (label, amount) ->
                                if(index == 1) {
                                    Spacer(GlanceModifier.width(1.dp).height(if(small) 33.dp else 44.dp).background(Color(0x99FFFFFF)))
                                    Spacer(GlanceModifier.width(12.dp))
                                }
                                Column(GlanceModifier.defaultWeight()) {
                                    Text(label,style = TextStyle(color = white,fontSize = 12.sp,fontWeight = FontWeight.Medium),maxLines = 1)
                                    val value = rupees(amount)
                                    val font = when { value.length > 10 -> 11; value.length > 7 -> 14; small || narrow -> 17; else -> 23 }
                                    Text(value,style = TextStyle(color = white,fontSize = font.sp,fontWeight = FontWeight.Bold),maxLines = 1)
                                }
                            }
                        }
                    }
                }
                val tiles = current.ifEmpty { listOf(Shortcut("+ Add",categories.first().id)) }
                Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 7.dp,vertical = 4.dp)) {
                    tiles.chunked(2).forEach { pair ->
                        Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                            pair.forEach { button ->
                                val params = actionParametersOf(shortcutKey to button.encode())
                                val action = if (button.paise == null) actionStartActivity<QuickEntryActivity>(params)
                                    else actionRunCallback<SavePreset>(params)
                                val icon = illustration(button.label,categories.find { it.id == button.category }?.name.orEmpty())
                                Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(3.dp)) {
                                    Row(GlanceModifier.fillMaxSize().cornerRadius(13.dp).background(pastel(icon)).clickable(action).padding(horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,verticalAlignment = Alignment.CenterVertically) {
                                        Image(ImageProvider(icon),null,GlanceModifier.size(if(narrow) 22.dp else if(small) 27.dp else 36.dp))
                                        Spacer(GlanceModifier.width(if(narrow) 4.dp else 8.dp))
                                        Column {
                                            val title = if(button.label == "+ Add") "Add" else button.label
                                            Text(title,style = TextStyle(color = ink,fontSize = if(narrow || small || title.length > 9) 12.sp else 15.sp,fontWeight = FontWeight.Bold),maxLines = 1)
                                            button.paise?.let {
                                                Text(rupees(it),style = TextStyle(color = ink,fontSize = if(narrow || small || it > 999999) 13.sp else 18.sp,fontWeight = FontWeight.Bold),maxLines = 1)
                                            }
                                        }
                                    }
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
