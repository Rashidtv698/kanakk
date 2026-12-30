package app.kanakk.tracker

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

data class Draft(
    val category: Long, val date: LocalDate, val id: Long = 0,
    val amount: String = "", val note: String = ""
) : java.io.Serializable

@Composable
fun Editor(vm: Tracker, item: Draft, categories: List<Category>, busy: Boolean, close: () -> Unit) {
    val new = item.id == 0L
    var amount by rememberSaveable { mutableStateOf(item.amount) }
    var category by rememberSaveable { mutableLongStateOf(item.category) }
    var date by rememberSaveable { mutableStateOf(item.date) }
    var note by rememberSaveable { mutableStateOf(item.note) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val paise = parsePaise(amount)
    val context = LocalContext.current
    AlertDialog(onDismissRequest = { if (!busy) close() },
        title = { Text(if (new) "Add expense" else "Edit expense") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amount.isNotEmpty() && paise == null)
                if (amount.isNotEmpty() && paise == null)
                    Text("Enter a positive amount with up to 10 digits and 2 decimal places.")
                Box {
                    OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) {
                        Text("Category · " + categories.find { it.id == category }?.name.orEmpty())
                    }
                    DropdownMenu(expanded, { expanded = false }) {
                        categories.filterNot { it.archived }.forEach { choice ->
                            DropdownMenuItem(text = { Text(choice.name) }, onClick = {
                                category = choice.id
                                expanded = false
                            })
                        }
                    }
                }
                OutlinedButton({
                    DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                        date.year, date.monthValue - 1, date.dayOfMonth).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                        show()
                    }
                }, Modifier.fillMaxWidth()) { Text(date.format(dayFormat)) }
                OutlinedTextField(note, { note = it.take(200) }, label = { Text("Note (optional)") }, maxLines = 3)
                if (!new) TextButton({ confirm = true }, enabled = !busy) {
                    Text("Delete expense", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = { TextButton(close, enabled = !busy) { Text("Cancel") } },
        confirmButton = {
            Button({ if (paise != null) vm.save(Purchase(paise, category, date, note.trim(), item.id), close) },
                enabled = !busy && paise != null) { Text("Save") }
        })
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Delete ₹${item.amount} expense?") },
        text = { Text("This cannot be undone.") },
        dismissButton = { TextButton({ confirm = false }) { Text("Keep") } },
        confirmButton = { TextButton({ vm.delete(item.id, close) }, enabled = !busy) { Text("Delete") } })
}

@Composable
fun Settings(vm: Tracker, theme: String, categories: List<Category>, busy: Boolean) {
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.transfer(uri)
    }
    var name by rememberSaveable { mutableStateOf("") }
    val duplicate = categories.any { it.name.equals(name.trim(), ignoreCase = true) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReminderSettings(vm, busy)
        HorizontalDivider()
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("System", "Light", "Dark").forEach { option ->
                FilterChip(theme == option, { vm.setTheme(option) }, { Text(option) }, enabled = !busy)
            }
        }
        HorizontalDivider()
        Text("Categories", style = MaterialTheme.typography.titleMedium)
        Text(categories.joinToString("  ·  ") { it.name })
        OutlinedTextField(name, { name = it.take(30) }, singleLine = true, isError = duplicate,
            label = { Text(if (duplicate) "Already exists" else "New category") })
        Button({ vm.add(name.trim()) { name = "" } }, enabled = name.isNotBlank() && !duplicate && !busy) {
            Text("Add category")
        }
        HorizontalDivider()
        WidgetSettings(categories)
        HorizontalDivider()
        Text("Move expenses from Kanakk Daily", style = MaterialTheme.typography.titleMedium)
        Text("Choose the ZIP made by Transfer-Daily.bat. Already imported entries are skipped.")
        OutlinedButton({ importFile.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = !busy) {
            Text("Import Kanakk Daily")
        }
        HorizontalDivider()
        Text("Stored only on this phone", style = MaterialTheme.typography.titleMedium)
        Text("Clearing app data, uninstalling Kanakk or losing the phone can erase your history.")
    }
}




