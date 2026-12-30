package app.kanakk.tracker

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Long.dateText() = LocalDate.ofEpochDay(this).format(dayFormat)

@Composable
private fun DateButton(day: Long, label: String, min: Long? = null, future: Boolean = false, change: (Long) -> Unit) {
    val context = LocalContext.current
    val date = LocalDate.ofEpochDay(day)
    OutlinedButton({
        DatePickerDialog(context, { _, year, month, d ->
            change(LocalDate.of(year, month + 1, d).toEpochDay())
        }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
            if (!future) datePicker.maxDate = System.currentTimeMillis()
            min?.let { datePicker.minDate = LocalDate.ofEpochDay(it).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
            show()
        }
    }) { Text("$label · ${day.dateText()}") }
}

@Composable
private fun AmountField(value: String, set: (String) -> Unit) {
    OutlinedTextField(value, set, label = { Text("Amount (₹)") }, singleLine = true,
        isError = value.isNotEmpty() && parsePaise(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun RoutineCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
private fun AmountLine(label: String, amount: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Text(rupees(amount), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RoutineScreen(vm: Tracker, loansPage: Boolean, categories: List<Category>, busy: Boolean, back: () -> Unit) {
    val routines = vm.routines
    val due by routines.pending.collectAsStateWithLifecycle(emptyList())
    val bills by routines.bills.collectAsStateWithLifecycle(emptyList())
    val recent by routines.recent.collectAsStateWithLifecycle(emptyList())
    val loans by routines.loans.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Bill?>(null) }
    var paying by remember { mutableStateOf<Occurrence?>(null) }
    var linking by remember { mutableStateOf<Occurrence?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var settling by remember { mutableStateOf<Loan?>(null) }
    val names = categories.associate { it.id to it.name }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton(back) { Text("‹ Home") }
                Button({
                    if (loansPage) adding = true else {
                        val day = LocalDate.now()
                        editing = Bill(label = "", paise = 0, category = categories.first().id,
                            start = day.toEpochDay(), dueDay = day.dayOfMonth, nextDay = day.toEpochDay())
                    }
                }, enabled = !busy && categories.isNotEmpty()) { Text(if (loansPage) "+ Add loan" else "+ Add bill") }
            }
            Text(if (loansPage) "Lent & Borrowed" else "Recurring expenses",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (loansPage) {
            item {
                Row(Modifier.fillMaxWidth().background(Color(0xFF064E40), RoundedCornerShape(20.dp)).padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (lent in listOf(true, false)) {
                        Column(Modifier.weight(1f)) {
                            Text(if (lent) "Owed to you" else "You owe", color = Color(0xFFB4EDCC))
                            Text(rupees(loans.filter { it.settled == null && it.lent == lent }.sumOf { it.paise }),
                                fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
                Text("Loans and repayments stay out of spending totals.", Modifier.padding(top = 10.dp))
            }
            if (loans.isEmpty()) item { Text("No loans recorded yet.") }
            for (closed in listOf(false, true)) {
                val group = loans.filter { (it.settled != null) == closed }
                if (group.isNotEmpty()) item {
                    Text(if (closed) "Settled" else "Outstanding", style = MaterialTheme.typography.titleLarge)
                }
                items(group, key = { "loan-${it.id}" }) { loan ->
                    RoutineCard {
                        AmountLine(loan.person, loan.paise)
                        Text((if (loan.lent) "Lent" else "Borrowed") + " · " + loan.day.dateText())
                        if (loan.note.isNotBlank()) Text(loan.note)
                        if (loan.settled == null) {
                            OutlinedButton({ settling = loan }, enabled = !busy) { Text("Mark settled") }
                        } else {
                            Text("Settled on " + loan.settled.dateText(), color = MaterialTheme.colorScheme.primary)
                            TextButton({ vm.write { routines.settle(loan.id, null) } }, enabled = !busy) { Text("Undo settlement") }
                        }
                    }
                }
            }
        } else {
            item {
                Text("Only confirmed payments count as spending. Link a purchase if you already recorded it.")
                Text("Due for review · ${due.size}", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge)
            }
            if (due.isEmpty()) item { Text("Nothing due today.") }
            items(due, key = { "due-${it.billId}-${it.due}" }) { row ->
                RoutineCard {
                    AmountLine(row.label, row.paise)
                    Text("${names[row.category]} · Due ${row.due.dateText()}")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button({ paying = row }, enabled = !busy) { Text("Paid") }
                        TextButton({ linking = row }, enabled = !busy) { Text("Link existing") }
                        TextButton({ vm.write { routines.resolve(row, skip = true) } }, enabled = !busy) { Text("Skip") }
                    }
                }
            }
            item { Text("Monthly schedule", style = MaterialTheme.typography.titleLarge) }
            if (bills.isEmpty()) item { Text("Add rent, a subscription or another monthly expense.") }
            items(bills, key = { "bill-${it.id}" }) { bill ->
                RoutineCard {
                    AmountLine(bill.label, bill.paise)
                    Text("${names[bill.category]} · Day ${bill.dueDay}")
                    Text(if (bill.active) "Next due ${bill.nextDay.dateText()}" else "Paused")
                    Row {
                        TextButton({ editing = bill }, enabled = !busy) { Text("Edit") }
                        TextButton({
                            vm.write { routines.save(bill.copy(active = !bill.active), LocalDate.now()) }
                        }, enabled = !busy) { Text(if (bill.active) "Pause" else "Resume") }
                    }
                }
            }
            if (recent.isNotEmpty()) item { Text("Recently reviewed", style = MaterialTheme.typography.titleLarge) }
            items(recent) { row ->
                Text("${row.label} · ${row.due.dateText()} · ${row.status}")
            }
        }
    }
    if (adding) LoanEditor(vm, busy) { adding = false }
    settling?.let { loan ->
        var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
        AlertDialog(onDismissRequest = { settling = null }, title = { Text("Settle ${rupees(loan.paise)} with ${loan.person}?") },
            text = { DateButton(day, "Settled", loan.day) { day = it } },
            dismissButton = { TextButton({ settling = null }) { Text("Cancel") } },
            confirmButton = { Button({ vm.write { routines.settle(loan.id, day); settling = null } }, enabled = !busy) { Text("Settle") } })
    }
    editing?.let { bill -> BillEditor(vm, bill, categories, busy) { editing = null } }
    paying?.let { row ->
        AlertDialog(onDismissRequest = { paying = null }, title = { Text("Record ${row.label}?") },
            text = { Text("Add ${rupees(row.paise)} to ${names[row.category]} on ${row.due.dateText()}?") },
            dismissButton = { TextButton({ paying = null }) { Text("Cancel") } },
            confirmButton = { Button({ vm.write { routines.resolve(row); paying = null } }, enabled = !busy) { Text("Confirm") } })
    }
    linking?.let { row -> LinkDialog(vm, row, names, busy) { linking = null } }
}

@Composable
private fun LinkDialog(vm: Tracker, row: Occurrence, names: Map<Long, String>, busy: Boolean, close: () -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(row.due))) }
    val available by remember(month) { vm.routines.available(month) }.collectAsStateWithLifecycle(emptyList())
    AlertDialog(onDismissRequest = close, title = { Text("Link ${row.label}") },
        text = {
            Column {
                Text("Choose a saved purchase. Its amount and date will stay unchanged.")
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ month = month.minusMonths(1) }) { Text("‹", fontSize = 22.sp) }
                    Text(month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)))
                    TextButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.now()) { Text("›", fontSize = 22.sp) }
                }
                if (available.isEmpty()) Text("No unlinked purchases this month.")
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(available.sortedByDescending { it.paise == row.paise }, key = { it.id }) { purchase ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                            vm.write { vm.routines.resolve(row, existing = purchase.id); close() }
                        }.padding(vertical = 12.dp)) {
                            AmountLine(purchase.note.ifBlank { names[purchase.category].orEmpty() }, purchase.paise)
                            Text(purchase.day.dateText(), style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }, confirmButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
private fun LoanEditor(vm: Tracker, busy: Boolean, close: () -> Unit) {
    var lent by rememberSaveable { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val paise = parsePaise(amount)
    AlertDialog(onDismissRequest = close, title = { Text("Add loan") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(lent, { lent = true }, { Text("I lent") })
                FilterChip(!lent, { lent = false }, { Text("I borrowed") })
            }
            OutlinedTextField(name, { name = it.take(60) }, label = { Text("Person") }, singleLine = true)
            AmountField(amount) { amount = it }
            DateButton(day, "Date") { day = it }
            OutlinedTextField(note, { note = it.take(200) }, label = { Text("Note (optional)") })
        }
    }, dismissButton = { TextButton(close) { Text("Cancel") } }, confirmButton = {
        Button({
            if (paise != null) vm.write { vm.routines.loan(Loan(0, name.trim(), lent, paise, day, note.trim())); close() }
        }, enabled = !busy && name.isNotBlank() && paise != null) { Text("Save") }
    })
}

@Composable
private fun BillEditor(vm: Tracker, bill: Bill, categories: List<Category>, busy: Boolean, close: () -> Unit) {
    val new = bill.id == 0L
    var name by rememberSaveable { mutableStateOf(bill.label) }
    var amount by rememberSaveable { mutableStateOf(if (new) "" else decimal(bill.paise)) }
    var day by rememberSaveable { mutableStateOf(bill.dueDay.toString()) }
    var start by rememberSaveable { mutableLongStateOf(bill.start) }
    var category by rememberSaveable { mutableLongStateOf(bill.category) }
    var menu by remember { mutableStateOf(false) }
    val paise = parsePaise(amount)
    val due = day.toIntOrNull()?.takeIf { it in 1..31 }
    AlertDialog(onDismissRequest = close, title = { Text(if (new) "Monthly bill" else "Edit future bills") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(50) }, label = { Text("Bill name") }, singleLine = true)
                AmountField(amount) { amount = it }
                Box {
                    OutlinedButton({ menu = true }) { Text("Category · " + categories.find { it.id == category }?.name.orEmpty()) }
                    DropdownMenu(menu, { menu = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, onClick = { category = c.id; menu = false })
                        }
                    }
                }
                DateButton(start, "Starts", future = true) { start = it }
                OutlinedTextField(day, { day = it.take(2) }, singleLine = true, label = { Text("Monthly due day (1–31)") },
                    isError = due == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text("Shorter months use the last day. " + if (new) "Past dates appear for review." else "Existing bills stay unchanged.")
            }
        }, dismissButton = { TextButton(close) { Text("Cancel") } }, confirmButton = {
            Button({
                if (paise != null && due != null) vm.write {
                    vm.routines.save(bill.copy(label = name.trim(), paise = paise, category = category,
                        dueDay = due, start = start), LocalDate.now())
                    close()
                }
            }, enabled = !busy && name.isNotBlank() && paise != null && due != null) { Text("Save") }
        })
}
