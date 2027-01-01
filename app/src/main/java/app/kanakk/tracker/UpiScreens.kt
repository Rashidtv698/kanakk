package app.kanakk.tracker






import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier


import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp



import java.time.*
import java.time.format.DateTimeFormatter

@Composable
fun UpiPaste(vm: Tracker, busy: Boolean) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth(), enabled = !busy) {
        Text("Review UPI text")
    }
    if (!open) return
    var text by remember { mutableStateOf("") }
    var duplicate by remember { mutableStateOf(false) }
    val parsed = remember(text) {
        parseUpi("com.google.android.apps.nbu.paisa.user",text.lines(),"paste",System.currentTimeMillis())
    }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("Review UPI text") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Paste a payment from today or type a line like Paid ₹80 to Cafe. Leave out account numbers, PINs and codes.")
                OutlinedTextField(text,{ text = it.take(800); duplicate = false },
                    Modifier.fillMaxWidth(),label = { Text("Payment text") },maxLines = 4)
                if (duplicate) Text("This reference is already recorded or reviewed.",color = MaterialTheme.colorScheme.error)
                else if(parsed != null) Text(rupees(parsed.amount) + "  " + parsed.merchant,fontWeight = FontWeight.Bold)
                else if(text.isNotBlank()) Text("No clear outgoing payment. Use + to enter it manually.")
                Text("Only the payment details go to Home for review. Your total stays unchanged until you confirm.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }, dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
        confirmButton = { Button({
            if(parsed != null) vm.write {
                val row = UpiEvent(parsed.key, parsed.amount, parsed.merchant, System.currentTimeMillis(),
                    LocalDate.now().toEpochDay())
                if(vm.upi.offer(row) == -1L) duplicate = true else open = false
            }
        },enabled = parsed != null && !busy && !duplicate) { Text("Send to review") } })
}

@Composable
fun UpiCard(vm: Tracker,event: UpiEvent,categories: List<Category>,busy: Boolean) {
    val matches by remember(event) { vm.upi.matches(event.day,event.paise) }.collectAsState(emptyList())
    val active = categories.filterNot { it.archived }
    val names = categories.associate { it.id to it.name }
    val key = event.eventKey
    var review by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(event.day).format(dayFormat)
    val time = Instant.ofEpochMilli(event.posted).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
    Surface(shape = RoundedCornerShape(18.dp),color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("UPI · Awaiting review",color = MaterialTheme.colorScheme.primary,fontWeight = FontWeight.Bold)
            Text(rupees(event.paise) + "  " + event.merchant,style = MaterialTheme.typography.titleLarge)
            Text("$date · $time",style = MaterialTheme.typography.bodySmall)
            if(matches.isNotEmpty()) Text("Same amount already recorded that day. Check before adding.",
                color = MaterialTheme.colorScheme.error)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button({ review = true },enabled = !busy && active.isNotEmpty()) { Text("Review") }
                TextButton({ linking = true },enabled = !busy) { Text("Already recorded") }
            }
            TextButton({ vm.write { vm.upi.finish(key,"dismissed",null) } },enabled = !busy) { Text("Dismiss") }
        }
    }
    if(linking) AlertDialog(onDismissRequest = { linking = false },title = { Text("Already recorded") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Choose a matching expense or close this suggestion without linking. Neither changes your total.")
                matches.forEach { row ->
                    OutlinedButton({ vm.write { vm.upi.link(key,row.id) } },enabled = !busy,modifier = Modifier.fillMaxWidth()) {
                        Text(listOf(row.note,names[row.category].orEmpty(),rupees(row.paise),
                            Instant.ofEpochMilli(row.created).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a")))
                            .filter { it.isNotBlank() }.joinToString(" · "))
                    }
                }
            }
        },dismissButton = { TextButton({ linking = false }) { Text("Cancel") } },
        confirmButton = { TextButton({ vm.write { vm.upi.finish(key,"recorded",null) } },enabled = !busy) { Text("Close without linking") } })
    if(review) {
        var amount by remember { mutableStateOf(decimal(event.paise)) }
        var note by remember { mutableStateOf(event.merchant) }
        var category by remember { mutableStateOf<Long?>(null) }
        val value = parsePaise(amount)
        val similar by remember(value) { vm.upi.matches(event.day,value ?: 0L) }.collectAsState(emptyList())
        AlertDialog(onDismissRequest = { review = false },title = { Text("Review payment") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$date · $time")
                    OutlinedTextField(amount,{ amount = it.take(13) },label = { Text("Amount (₹)") },singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),isError = value == null)
                    if(similar.isNotEmpty()) Text("Another expense has this amount. Confirm only if this is a separate purchase.",
                        color = MaterialTheme.colorScheme.error)
                    OutlinedTextField(note,{ note = it.take(200) },label = { Text("Merchant or note") })
                    Text("Choose category")
                    active.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { cat ->
                                FilterChip(category == cat.id,{ category = cat.id },{ Text(cat.name) },Modifier.weight(1f))
                            }
                        }
                    }
                }
            },dismissButton = { TextButton({ review = false }) { Text("Cancel") } },
            confirmButton = { Button({
                val chosen = category
                if(value != null && chosen != null) vm.write { vm.upi.confirm(key,value,chosen,note) }
            },enabled = !busy && value != null && category != null) { Text("Confirm expense") } })
    }
}
