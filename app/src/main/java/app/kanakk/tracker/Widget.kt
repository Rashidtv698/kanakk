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
        val theme = context.preferences.data.map { it[themeKey] }.distinctUntilChanged()
        val voicePreference = context.voicePreference()
        val initialVoice = voicePreference.first()
        val initialTheme = theme.first()
        val expenses = repo.month(month)
        val initial = buttons.first()
        val initialLedger = expenses.first()
        provideContent {
            val current by buttons.collectAsState(initial)
            val ledger by expenses.collectAsState(initialLedger)
            val voiceEnabled by voicePreference.collectAsState(initialVoice)
            val appearance by theme.collectAsState(initialTheme)
            val systemDark = context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val dark = appearance == "Dark" || (appearance != "Light" && systemDark)
            val palette = monsoonPalette(dark)
            val size = LocalSize.current
            val small = size.height < 290.dp
            val narrow = size.width < 280.dp
            val rows = ((current.size + 1) / 2).coerceAtLeast(1)
            val brand = if (small) 34.dp else 43.dp
            // Reserve the rows first so taller launchers don't distribute extra space between presets.
            val rowHeight = ((size.height - brand - 10.dp - 62.dp) / rows.toFloat() - 2.dp)
                .coerceIn(32.dp,if(small) 42.dp else 48.dp)
            val white = ColorProvider(Color.White)
            val open = actionStartActivity<MainActivity>()
            Column(GlanceModifier.fillMaxSize().cornerRadius(22.dp).background(palette.background)
                .padding(horizontal = 7.dp,vertical = 4.dp)) {
                Row(GlanceModifier.fillMaxWidth().height(brand).clickable(open).padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(R.drawable.kanakk_badge),null,GlanceModifier.size(if(small) 30.dp else 36.dp))
                        Text(" Kanakk",GlanceModifier.defaultWeight(),style = TextStyle(color = ColorProvider(palette.onSurface),
                            fontSize = 21.sp,fontWeight = FontWeight.Bold))
                        if (voiceEnabled) {
                            val voice = actionParametersOf(ActionParameters.Key<String>("voice") to "yes")
                            Image(ImageProvider(R.drawable.pic_mic),"Voice entry",GlanceModifier.size(if(small) 30.dp else 34.dp)
                                .cornerRadius(17.dp).background(Lime).clickable(actionStartActivity<QuickEntryActivity>(voice)).padding(5.dp))
                            Spacer(GlanceModifier.width(15.dp))
                        }
                        Text("↗",style = TextStyle(color = ColorProvider(palette.primary),fontSize = 21.sp,fontWeight = FontWeight.Bold))
                }
                Box(GlanceModifier.fillMaxWidth().defaultWeight().cornerRadius(16.dp).clickable(open)) {
                    Image(ImageProvider(Hills.header(dark)),null,GlanceModifier.fillMaxSize(),contentScale = ContentScale.FillBounds)
                    Row(GlanceModifier.fillMaxSize().background(Color(0x35002D24)).padding(horizontal = if(narrow) 7.dp else 12.dp,
                        vertical = if(small) 3.dp else 6.dp),verticalAlignment = Alignment.CenterVertically) {
                        val heading = month.format(DateTimeFormatter.ofPattern(if(narrow) "MMM" else "MMMM",Locale.ENGLISH))
                        listOf("Today" to ledger.spentOn(today), heading to ledger.total).forEachIndexed { index, (label, amount) ->
                            if(index == 1) {
                                Spacer(GlanceModifier.width(1.dp).height(if(small) 43.dp else 56.dp).background(Color(0x99FFFFFF)))
                                Spacer(GlanceModifier.width(if(narrow) 6.dp else 10.dp))
                            }
                            Column(GlanceModifier.defaultWeight()) {
                                Text(label,style = TextStyle(color = white,fontSize = if(small || narrow) 14.sp else 17.sp,
                                    fontWeight = FontWeight.Bold),maxLines = 1)
                                val value = rupees(amount)
                                val available = (size.width.value - (if(narrow) 45 else 60)) / 2f
                                val fit = (available / (.59f * value.length) / context.resources.configuration.fontScale).toInt()
                                val font = fit.coerceIn(9,if(narrow) 27 else if(small) 31 else 34)
                                Text(value,style = TextStyle(color = white,fontSize = font.sp,fontWeight = FontWeight.Bold),maxLines = 1)
                            }
                        }
                    }
                }
                val tiles = current.ifEmpty { listOf(Shortcut("+ Add",categories.first().id)) }
                Column(GlanceModifier.fillMaxWidth()) {
                    tiles.chunked(2).forEach { pair ->
                        Spacer(GlanceModifier.height(2.dp))
                        Row(GlanceModifier.fillMaxWidth().height(rowHeight)) {
                            pair.forEach { button ->
                                val params = actionParametersOf(shortcutKey to button.encode())
                                val action = if (button.paise == null) actionStartActivity<QuickEntryActivity>(params)
                                    else actionRunCallback<SavePreset>(params)
                                val icon = illustration(button.label,categories.find { it.id == button.category }?.name.orEmpty())
                                val nightTile = dark && icon != R.drawable.pic_add
                                val ink = ColorProvider(if(nightTile) palette.onSurface else Ink)
                                val background = if(nightTile) palette.surfaceContainerHigh else pastel(icon)
                                Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 1.dp),contentAlignment = Alignment.Center) {
                                    Row(GlanceModifier.fillMaxSize().cornerRadius(9.dp).background(background).clickable(action).padding(horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,verticalAlignment = Alignment.CenterVertically) {
                                        Image(ImageProvider(icon),null,GlanceModifier.size(if(narrow || small) 23.dp else 30.dp))
                                        Spacer(GlanceModifier.width(if(narrow) 4.dp else 8.dp))
                                        Column {
                                            val title = if(button.label == "+ Add") "Add" else button.label
                                            Text(title,style = TextStyle(color = ink,fontSize = if(narrow || small || title.length > 9) 12.sp else 14.sp,fontWeight = FontWeight.Bold),maxLines = 1)
                                            button.paise?.let {
                                                Text(rupees(it),style = TextStyle(color = ink,fontSize = if(narrow || small || it > 999999) 13.sp else 16.sp,fontWeight = FontWeight.Bold),maxLines = 1)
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
