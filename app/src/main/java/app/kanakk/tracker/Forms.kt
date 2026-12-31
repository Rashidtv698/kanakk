package app.kanakk.tracker

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.*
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Editor(vm: Tracker, item: Draft, categories: List<Category>, busy: Boolean, startVoice: Boolean = false, close: () -> Unit) {
    val enabled by vm.voiceEnabled.collectAsState(null)
    var voice by rememberSaveable { mutableStateOf(startVoice) }
    var correction by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(enabled) { if(enabled == false) voice = false }
    val new = item.id == 0L
    var amount by rememberSaveable { mutableStateOf(item.amount) }
    var category by rememberSaveable { mutableLongStateOf(item.category) }
    var date by rememberSaveable { mutableStateOf(item.date) }
    var note by rememberSaveable { mutableStateOf(item.note) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val paise = parsePaise(amount)
    val context = LocalContext.current
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    var replaceAmount by rememberSaveable { mutableStateOf(!new) }
    val active = categories.filterNot { it.archived }
    val order = listOf("Food","Travel","Fuel","Shopping","Bills","Recharge","Other")
    val choices = active.sortedBy { order.indexOf(it.name).takeIf { n -> n >= 0 } ?: 7 }.take(7)
    val selected = categories.find { it.id == category }
    val tiles = if (selected != null && selected !in choices) choices.take(6) + selected else choices
    val shape = RoundedCornerShape(14.dp)
    ModalBottomSheet(onDismissRequest = { if (!busy) close() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, dragHandle = {
            Box(Modifier.padding(top = 11.dp).size(42.dp,5.dp).background(Color.Gray,CircleShape))
        }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp,6.dp,16.dp,18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (new) "Add expense" else "Edit expense",Modifier.weight(1f),fontSize = 23.sp,fontWeight = FontWeight.Black)
                if (new && enabled == true) IconButton({ voice = true },enabled = !busy,
                    modifier = Modifier.background(Lime,CircleShape)) {
                    Icon(painterResource(R.drawable.pic_mic),"Voice entry",tint = Ink)
                }
                if (!new) IconButton({ confirm = true },enabled = !busy) {
                    Icon(Icons.Default.Delete,"Delete expense",tint = MaterialTheme.colorScheme.error)
                }
                IconButton(close,enabled = !busy) { Icon(Icons.Default.Close,"Close") }
            }
            Row(Modifier.fillMaxWidth(),Arrangement.Center,Alignment.CenterVertically) {
                val size = when { amount.length > 10 -> 27; amount.length > 6 -> 38; else -> 55 }
                Text("₹" + amount.ifEmpty { "0" },fontSize = size.sp,lineHeight = 64.sp,fontWeight = FontWeight.Black)
                Box(Modifier.padding(start = 4.dp).size(3.dp,48.dp).background(Lime))
            }
            if(correction && amount.isBlank()) Text("Enter the amount to continue",color = MaterialTheme.colorScheme.error)
            Text("Category",fontWeight = FontWeight.Bold)
            (tiles + listOf<Category?>(null)).chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { cat ->
                        val name = cat?.name ?: "More"
                        val icon = illustration(name)
                        val on = cat?.id == category
                        Box(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().clickable {
                                if (cat == null) expanded = true else category = cat.id
                            },horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height(53.dp).background(if(on) Color(0xFFD5F6D6) else pastel(icon),shape)
                                    .then(if(on) Modifier.border(2.dp,Pine,shape) else Modifier), contentAlignment = Alignment.Center) {
                                    Image(painterResource(icon),null,Modifier.size(39.dp))
                                }
                                Text(name,fontWeight = FontWeight.Bold,fontSize = 13.sp,lineHeight = 20.sp,maxLines = 1,overflow = TextOverflow.Ellipsis)
                            }
                            if(on) Icon(Icons.Default.Check,"Selected",Modifier.align(Alignment.TopEnd).offset(3.dp,(-3).dp)
                                .size(21.dp).background(Pine,CircleShape).padding(3.dp),tint = Color.White)
                            if(cat == null) DropdownMenu(expanded,{ expanded = false }) {
                                active.forEach { choice ->
                                    DropdownMenuItem(text = { Text(choice.name) },leadingIcon = { Pic(illustration(choice.name),30.dp) },
                                        onClick = { category = choice.id; expanded = false })
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({
                    DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                        date.year, date.monthValue - 1, date.dayOfMonth).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                        show()
                    }
                },Modifier.weight(1f),shape = shape,contentPadding = PaddingValues(5.dp)) {
                    Icon(Icons.Default.DateRange,null,Modifier.size(18.dp))
                    Text(if(date == LocalDate.now()) "  Today  " else " " + date.toString())
                    Icon(Icons.Default.KeyboardArrowDown,null,Modifier.size(18.dp))
                }
                OutlinedButton({ noteOpen = true },Modifier.weight(1.15f),shape = shape,contentPadding = PaddingValues(5.dp)) {
                    Icon(Icons.Default.Edit,null,Modifier.size(18.dp))
                    Text("  " + note.ifBlank { "Add a note" },maxLines = 1,overflow = TextOverflow.Ellipsis)
                }
            }
            "123456789.0⌫".chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { digit ->
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).border(1.dp,MaterialTheme.colorScheme.outlineVariant,shape)
                            .clickable {
                                amount = amountKey(if(replaceAmount && digit != '⌫') "" else amount,digit.toString())
                                replaceAmount = false
                            }.semantics { if(digit == '⌫') contentDescription = "Backspace" },contentAlignment = Alignment.Center) {
                            Text(digit.toString(),fontSize = 24.sp,fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Button({ if (paise != null) vm.save(Purchase(paise,category,date,note.trim(),item.id),close) },
                Modifier.padding(top = 7.dp).fillMaxWidth().heightIn(min = 52.dp), shape = shape,
                enabled = !busy && paise != null) {
                Icon(Icons.Default.Check,null)
                Spacer(Modifier.width(12.dp))
                Text(if(new) "Save expense" else "Save changes",fontSize = 18.sp,fontWeight = FontWeight.Bold)
            }
        }
    }
    if(voice && enabled == true) VoiceDialog({ voice = false }) { suggestion ->
        amount = suggestion.amount.orEmpty()
        correction = amount.isEmpty()
        replaceAmount = !correction
        val target = active.find { it.name.equals(suggestion.category,true) }
        category = target?.id ?: active.find { it.name == "Other" }?.id ?: category
        if(suggestion.note.isNotBlank()) note = suggestion.note
        voice = false
    }
    if (noteOpen) {
        var draft by rememberSaveable { mutableStateOf(note) }
        AlertDialog(onDismissRequest = { noteOpen = false },title = { Text("Expense note") },
            text = { OutlinedTextField(draft,{ draft = it.take(200) },label = { Text("Note (optional)") },maxLines = 3) },
            dismissButton = { TextButton({ noteOpen = false }) { Text("Cancel") } },
            confirmButton = { Button({ note = draft; noteOpen = false }) { Text("Done") } })
    }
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
        Surface(shape = RoundedCornerShape(18.dp),color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(14.dp)) { ReminderSettings(vm, busy) }
        }
        HorizontalDivider()
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("System", "Light", "Dark").forEach { option ->
                Surface(onClick = { vm.setTheme(option) },enabled = !busy,modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),border = BorderStroke(2.dp, if(theme == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Panorama(Modifier.fillMaxWidth().height(52.dp),option == "Dark" || option == "System" && isSystemInDarkTheme())
                        Text(option,Modifier.padding(7.dp),fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        HorizontalDivider()
        val voiceEnabled by vm.voiceEnabled.collectAsState(null)
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Voice entry",style = MaterialTheme.typography.titleMedium)
                Text("Show microphone in Add expense and the widget",style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = voiceEnabled == true,onCheckedChange = vm::setVoiceEnabled,
                enabled = !busy && voiceEnabled != null,
                modifier = Modifier.semantics { contentDescription = "Enable voice entry" })
        }
        if (voiceEnabled == true) VoiceLanguage()
        HorizontalDivider()
        Text("Categories", style = MaterialTheme.typography.titleMedium)
        categories.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { category ->
                    Row(Modifier.weight(1f),verticalAlignment = Alignment.CenterVertically) {
                        Pic(illustration(category.name),30.dp)
                        Text(category.name,Modifier.padding(start = 7.dp),fontSize = 14.sp)
                    }
                }
            }
        }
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
