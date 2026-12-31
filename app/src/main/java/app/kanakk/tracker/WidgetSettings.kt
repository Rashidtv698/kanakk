package app.kanakk.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

class QuickEntryActivity : ComponentActivity() {
    private val tracker by viewModels<Tracker>()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContent {
            val categories by tracker.categories.collectAsStateWithLifecycle(emptyList())
            val busy by tracker.busy.collectAsStateWithLifecycle()
            val error by tracker.error.collectAsStateWithLifecycle()
            val theme by tracker.theme.collectAsStateWithLifecycle("System")
            val dark = theme == "Dark" || theme == "System" && isSystemInDarkTheme()
            Monsoon(dark) {
                if (categories.isNotEmpty()) {
                    val category = remember(categories) {
                        val data = intent.getStringExtra("shortcut")?.let { org.json.JSONArray(it) }
                        categories.firstOrNull { it.id == data?.getLong(1) } ?: categories.first()
                    }
                    Editor(tracker, Draft(category.id, LocalDate.now()), categories, busy, intent.getStringExtra("voice") == "yes") { finish() }
                }
                if (error != null) AlertDialog(onDismissRequest = { tracker.error.value = null },
                    text = { Text(error.orEmpty()) }, confirmButton = {
                        TextButton({ tracker.error.value = null }) { Text("OK") }
                    })
            }
        }
    }
}

@Composable
fun WidgetSettings(categories: List<Category>) {
    if (categories.isEmpty()) return
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val saved by remember(categories) { context.shortcuts(categories) }.collectAsStateWithLifecycle(emptyList())
    var buttons by remember(saved) { mutableStateOf(saved) }
    var editing by remember { mutableIntStateOf(-1) }
    var deleting by remember { mutableIntStateOf(-1) }
    fun save(list: List<Shortcut>) {
        buttons = list
        scope.launch { context.storeShortcuts(list) }
    }
    Text("Home screen widget", style = MaterialTheme.typography.titleMedium)
    Text("Tap to edit. Hold and drag a row to reorder. Changes save automatically.")
    Column {
        buttons.forEachIndexed { index, button ->
            Row(Modifier.fillMaxWidth().height(56.dp).pointerInput(saved, index) {
                var delta = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { delta = 0f },
                    onDragCancel = { buttons = saved },
                    onDragEnd = { save(buttons) }
                ) { change, movement ->
                    change.consume()
                    delta += movement.y
                    val destination = (index + (delta / size.height).roundToInt()).coerceIn(saved.indices)
                    buttons = saved.moveButton(index, destination)
                }
            }, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Edit shortcut") { editing = index },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pic(illustration(button.label, categories.find { it.id == button.category }?.name.orEmpty()), 34.dp)
                    Text(button.title, style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton({ save(buttons.moveButton(index, index - 1)) },
                    enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move up") }
                IconButton({ save(buttons.moveButton(index, index + 1)) },
                    enabled = index < buttons.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Move down") }
                IconButton({ deleting = index }) {
                    Icon(Icons.Default.Delete, "Delete ${button.title}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (buttons.size < 6) {
        OutlinedButton({ editing = buttons.size }) { Text("+ Add button") }
    }
    buttons.getOrNull(deleting)?.let { target ->
        AlertDialog(onDismissRequest = { deleting = -1 },
            title = { Text("Delete ${target.title} button?") },
            text = { Text("This removes the shortcut from your widget. Saved expenses stay in History.") },
            dismissButton = { TextButton({ deleting = -1 }) { Text("Cancel") } },
            confirmButton = {
                TextButton({
                    save(buttons.withoutButton(deleting))
                    deleting = -1
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            })
    }
    if (editing < 0) return
    val adding = editing == buttons.size
    val current = if (adding) Shortcut("", categories.first().id) else buttons.getOrNull(editing) ?: return
    var label by remember(current) { mutableStateOf(current.label) }
    var amount by remember(current) { mutableStateOf(current.paise?.let { decimal(it) }.orEmpty()) }
    var category by remember(current) { mutableLongStateOf(current.category) }
    var expanded by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { editing = -1 }, title = { Text(if (adding) "Add widget button" else "Edit widget button") },
        text = {
            Column {
                OutlinedTextField(label, { label = it.take(14) }, label = { Text("Label") }, singleLine = true)
                Box {
                    TextButton({ expanded = true }) { Text("Category · " + categories.first { it.id == category }.name) }
                    DropdownMenu(expanded, { expanded = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, onClick = { category = c.id; expanded = false })
                        }
                    }
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Preset amount (₹)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Leave blank to enter the amount each time.")
            }
        },
        dismissButton = { TextButton({ editing = -1 }) { Text("Cancel") } },
        confirmButton = {
            Button({
                val shortcut = Shortcut(label.trim(), category, parsePaise(amount))
                save(if (adding) buttons + shortcut else buttons.toMutableList().apply { this[editing] = shortcut })
                editing = -1
            }, enabled = label.isNotBlank() && (amount.isBlank() || parsePaise(amount) != null)) { Text("Save") }
        })
}
