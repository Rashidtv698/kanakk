package app.kanakk.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val tracker by viewModels<Tracker>()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent {
            val theme by tracker.theme.collectAsStateWithLifecycle("System")
            val dark = theme == "Dark" || (theme == "System" && isSystemInDarkTheme())
            Monsoon(dark) {
                Dashboard(tracker, theme)
            }
        }
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

@Composable
private fun Dashboard(vm: Tracker, theme: String) {
    val suggestions by remember(vm) { vm.upi.pending() }.collectAsStateWithLifecycle(emptyList())
    val pending by vm.routines.pending.collectAsStateWithLifecycle(emptyList())
    val categories by vm.categories.collectAsStateWithLifecycle(emptyList())
    val month by vm.month.collectAsStateWithLifecycle()
    val result by vm.ledger.collectAsStateWithLifecycle(null)
    val allEntries = result?.takeIf { it.first == month }?.second
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            val now = LocalDate.now()
            if (now != today) {
                if (month == YearMonth.from(today)) vm.month.value = YearMonth.from(now)
                today = now
            }
        }
    }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf<Long?>(null) }
    var annual by rememberSaveable { mutableStateOf(false) }
    var year by rememberSaveable { mutableIntStateOf(month.year) }
    var query by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf(false) }
    val ledger = remember(allEntries, page, filter, query, categories) {
        if (page == 1 && (filter != null || query.isNotBlank())) allEntries?.let { data ->
            Ledger(data.entries.filter { row ->
                (filter == null || row.category == filter) && (query.isBlank() ||
                    row.note.contains(query, true) || categories.any { it.id == row.category && it.name.contains(query,true) } ||
                    decimal(row.paise).contains(query))
            })
        } else allEntries
    }
    fun openCategory(id: Long) {
        filter = id
        page = 1
    }
    var editing by rememberSaveable { mutableStateOf<Draft?>(null) }
    val current = YearMonth.from(today)
    LaunchedEffect(today) {
        vm.routines.reconcile(today)
        refreshWidgets(vm.getApplication())
    }
    fun add() {
        editing = Draft(filter ?: categories.first().id, if (month == current) today else month.atEndOfMonth())
    }
    BackHandler(page != 0 && editing == null) {
        if (search) { search = false; query = "" } else if (filter != null) filter = null else page = 0
    }
    Scaffold(bottomBar = {
        Dock(page, categories.isNotEmpty() && !busy) { i ->
            if (i == 2) add() else {
                filter = null; query = ""; search = false; page = i
            }
        }
    }) { inset ->
        val names = categories.associateBy { it.id }
        if (page == 5 || page == 6) {
            Box(Modifier.padding(inset).imePadding()) {
                RoutineScreen(vm, page == 6, categories, busy) { page = 0 }
            }
        } else key(page, month, filter, annual) {
            LazyColumn(Modifier.fillMaxSize().padding(inset).imePadding(),
                contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Brand(page != 0)
                        if (page == 0) MonthPicker(month,current) { vm.month.value = it }
                        if (page == 1) IconButton({ search = !search; query = "" }) {
                            Icon(if (search) Icons.Default.Close else Icons.Default.Search,"Search history")
                        }
                    }
                    if (page != 0) Text(when(page) { 1 -> "History"; 3 -> "Insights"; else -> "Settings" },
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                    if (page == 1 && search) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Find a note, category or amount") })
                }
                if (page == 3) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(!annual, { annual = false }, { Text("Monthly") })
                        FilterChip(annual, {
                            if (!annual) year = month.year
                            annual = true
                        }, { Text("Yearly") })
                    }
                }
                if (page == 3 && annual) {
                    item {
                        YearPanel(vm, year, today, { year = it }) { chosen ->
                            vm.month.value = chosen
                            annual = false
                            page = 1
                        }
                    }
                } else if (page == 4) {
                    item { Settings(vm, theme, categories, busy) }
                } else {
                    if (page != 0) item {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            IconButton({ vm.month.value = month.minusMonths(1) }) { Icon(Icons.Default.KeyboardArrowLeft, "Previous month") }
                            MonthPicker(month,current) { vm.month.value = it }
                            IconButton({ vm.month.value = month.plusMonths(1) }, enabled = month < current) {
                                Icon(Icons.Default.KeyboardArrowRight, "Next month")
                            }
                        }
                    }
                    if (page == 1) item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(filter == null, { filter = null }, { Text("All") })
                            categories.forEach { cat ->
                                FilterChip(filter == cat.id, { filter = if (filter == cat.id) null else cat.id },
                                    { Text(cat.name) }, leadingIcon = { Pic(illustration(cat.name),23.dp) })
                            }
                        }
                    }
                    if (ledger == null || categories.isEmpty()) item { CircularProgressIndicator() }
                    else {
                        item {
                            val home = page == 0 && month == current
                            SpendingHero(when {
                                filter != null -> "Category total"
                                query.isNotBlank() -> "Search results"
                                home -> "Spent today"
                                else -> "Spent this month"
                            }, if(home) ledger.spentOn(today) else ledger.total,
                                when {
                                    home -> "This month   " + rupees(ledger.total)
                                    month == current -> "Today   " + rupees(ledger.spentOn(today))
                                    else -> "${ledger.entries.size} purchases"
                                }, page == 0)
                        }
                        if (page == 0) items(suggestions,key = { "upi-" + it.eventKey }) {
                            UpiCard(vm,it,categories,busy)
                        }
                        if (page == 0) item { Shortcuts(pending.size) { page = it } }
                        if (page == 0) item { UpiPaste(vm,busy) }
                        if (page == 3) item { ComparisonPanel(vm, month, today, ledger) }
                        if (ledger.entries.isEmpty()) item {
                            Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if(filter != null || query.isNotBlank()) "No matching purchases" else "No purchases this month")
                                Button(onClick = { add() }, Modifier.padding(top = 12.dp)) { Text("Add expense") }
                            }
                        } else when (page) {
                            0 -> {
                                item { CategoryChart(ledger, names, ::openCategory, compact = true) }
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Recent expenses", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        TextButton({ page = 1 }) { Text("See all  ›") }
                                    }
                                }
                                items(ledger.entries.take(5), key = { it.id }) { entry ->
                                    Entry(entry, names[entry.category], true) { editing = Draft(entry.category, entry.date, entry.id, decimal(entry.paise), entry.note) }
                                }
                            }
                            1 -> ledger.daily.forEach { (day, entries) ->
                                item {
                                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp)).padding(10.dp)) {
                                        Text(day.format(dayFormat), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                                        Text(rupees(entries.sumOf { it.paise }), fontWeight = FontWeight.Bold)
                                    }
                                }
                                items(entries, key = { it.id }) { entry ->
                                    Entry(entry, names[entry.category], false) { editing = Draft(entry.category, entry.date, entry.id, decimal(entry.paise), entry.note) }
                                }
                            }
                            3 -> item { CategoryChart(ledger, names, ::openCategory) }
                        }
                    }
                }
            }
        }
    }
    editing?.let { entry ->
        Editor(vm, entry, categories, busy) { editing = null }
    }
    error?.let { message ->
        AlertDialog(onDismissRequest = { vm.error.value = null }, text = { Text(message) },
            confirmButton = { TextButton({ vm.error.value = null }) { Text("OK") } })
    }
}

@Composable
private fun Entry(entry: Purchase, category: Category?, showDate: Boolean, edit: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = edit).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Pic(illustration(entry.note,category?.name.orEmpty()))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            val name = category?.name.orEmpty()
            Text(entry.note.ifEmpty { name }, fontWeight = FontWeight.Bold)
            val time = entry.created?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
                ?.takeIf { it.toLocalDate() == entry.date }?.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
            val detail = listOfNotNull(name.takeIf { entry.note.isNotEmpty() }, time?.takeIf { !showDate || entry.date == LocalDate.now() } ?: entry.date.format(dayFormat).takeIf { showDate })
            if (detail.isNotEmpty()) Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
        Text(rupees(entry.paise), fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
    HorizontalDivider()
}
