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
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF82DFB4))
                else lightColorScheme(primary = Color(0xFF00694E), background = Color(0xFFF7F8F4),
                    secondaryContainer = Color(0xFFD1F2DF), surface = Color(0xFFF7F8F4))) {
                Dashboard(tracker, theme)
            }
        }
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

@Composable
private fun Dashboard(vm: Tracker, theme: String) {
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
    val ledger = remember(allEntries, page, filter) {
        if (page == 1 && filter != null) allEntries?.let { data ->
            Ledger(data.entries.filter { it.category == filter })
        } else allEntries
    }
    fun openCategory(id: Long) {
        filter = id
        page = 1
    }
    var editing by rememberSaveable { mutableStateOf<Draft?>(null) }
    val pages = listOf("Home", "History", "Add", "Insights", "Settings")
    val icons = listOf(Icons.Default.Home, Icons.Default.List, Icons.Default.Add, Icons.Default.DateRange, Icons.Default.Settings)
    val current = YearMonth.from(today)
    LaunchedEffect(today) {
        vm.routines.reconcile(today)
        refreshWidgets(vm.getApplication())
    }
    fun add() {
        editing = Draft(filter ?: categories.first().id, if (month == current) today else month.atEndOfMonth())
    }
    BackHandler(page != 0 && editing == null) {
        if (filter != null) filter = null else page = 0
    }
    Scaffold(bottomBar = {
        NavigationBar {
            pages.forEachIndexed { i, label ->
                if (i == 2) {
                    FilledIconButton(onClick = { add() }, enabled = categories.isNotEmpty() && !busy,
                        modifier = Modifier.size(52.dp)) { Icon(icons[i], "Add expense") }
                } else NavigationBarItem(selected = page == i, onClick = { filter = null; page = i },
                    icon = { Icon(icons[i], null) }, label = { Text(label, fontSize = 11.sp) })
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
                contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(if (page == 0) "Kanakk" else pages[page], style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold)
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
                    item {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            IconButton({ vm.month.value = month.minusMonths(1) }) { Icon(Icons.Default.KeyboardArrowLeft, "Previous month") }
                            Text(month.format(monthFormat), style = MaterialTheme.typography.titleMedium)
                            IconButton({ vm.month.value = month.plusMonths(1) }, enabled = month < current) {
                                Icon(Icons.Default.KeyboardArrowRight, "Next month")
                            }
                        }
                    }
                    if (page == 1 && filter != null) item {
                        InputChip(selected = true, onClick = { filter = null },
                            label = { Text(filter?.let { names[it]?.name } ?: "Category") },
                            trailingIcon = { Icon(Icons.Default.Close, "Clear category filter") })
                    }
                    if (ledger == null || categories.isEmpty()) item { CircularProgressIndicator() }
                    else {
                        item {
                            Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF064E40), contentColor = Color.White) {
                                Column(Modifier.fillMaxWidth().padding(22.dp)) {
                                    Text(if (filter != null) "Category total" else if (month == current && page == 0) "Spent today" else "Spent this month")
                                    val primary = if (month == current && page == 0) ledger.spentOn(today) else ledger.total
                                    Text(rupees(primary), fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(12.dp))
                                    Text(if (month == current && page == 0) "This month   " + rupees(ledger.total)
                                        else if (month == current) "Today   " + rupees(ledger.spentOn(today))
                                        else "${ledger.entries.size} purchases",
                                        color = Color(0xFFB4EDCC), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        if (page == 0) item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({ page = 5 }, Modifier.weight(1f), contentPadding = PaddingValues(8.dp)) {
                                    Text(if (pending.isEmpty()) "Recurring" else "Recurring (${pending.size} due)")
                                }
                                OutlinedButton({ page = 6 }, Modifier.weight(1f), contentPadding = PaddingValues(8.dp)) {
                                    Text("Lent & Borrowed")
                                }
                            }
                        }
                        if (page == 3) item { ComparisonPanel(vm, month, today, ledger) }
                        if (ledger.entries.isEmpty()) item {
                            Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No purchases this month")
                                Button(onClick = { add() }, Modifier.padding(top = 12.dp)) { Text("Add expense") }
                            }
                        } else when (page) {
                            0 -> {
                                item { CategoryChart(ledger, names, ::openCategory) }
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Latest expenses", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        TextButton({ page = 1 }) { Text("View all") }
                                    }
                                }
                                items(ledger.entries.take(5), key = { it.id }) { entry ->
                                    Entry(entry, names[entry.category], true) { editing = Draft(entry.category, entry.date, entry.id, decimal(entry.paise), entry.note) }
                                }
                            }
                            1 -> ledger.daily.forEach { (day, entries) ->
                                item {
                                    Row(Modifier.padding(top = 12.dp)) {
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
        Box(Modifier.size(12.dp).background(Color(category?.color ?: 0xFF649A59), CircleShape))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            val name = category?.name.orEmpty()
            Text(entry.note.ifEmpty { name }, fontWeight = FontWeight.Medium)
            val detail = listOfNotNull(name.takeIf { entry.note.isNotEmpty() }, entry.date.format(dayFormat).takeIf { showDate })
            if (detail.isNotEmpty()) Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
        Text(rupees(entry.paise), fontWeight = FontWeight.Bold)
    }
    HorizontalDivider()
}

