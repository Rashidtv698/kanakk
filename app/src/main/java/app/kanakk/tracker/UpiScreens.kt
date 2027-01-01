package app.kanakk.tracker

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.*
import java.time.format.DateTimeFormatter

private fun Context.hasUpiAccess(): Boolean {
    val listener = ComponentName(this,UpiListener::class.java)
    return if(android.os.Build.VERSION.SDK_INT >= 27)
        getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
    else android.provider.Settings.Secure.getString(contentResolver,"enabled_notification_listeners")
        ?.split(':')?.any { ComponentName.unflattenFromString(it) == listener } == true
}

@Composable
fun UpiSettings(vm: Tracker,busy: Boolean) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(context.hasUpiAccess()) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e ->
            if(e == Lifecycle.Event.ON_RESUME) allowed = context.hasUpiAccess()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val config by remember(vm) { vm.upi.setting() }.collectAsState(null)
    var setup by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    fun openAccess() {
        try { context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        catch (_: Exception) { unavailable = true }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("UPI suggestions",style = MaterialTheme.typography.titleMedium)
            Text(when {
                config == null -> "Review outgoing payments before adding them."
                !allowed -> "Paused · Notification access is off"
                else -> paymentApps[config?.source].orEmpty() + " · Review on Home"
            },style = MaterialTheme.typography.bodySmall)
        }
        Switch(config != null, { on ->
            if(on) setup = true else vm.write { vm.upi.change(null) }
        },enabled = !busy,modifier = Modifier.semantics { contentDescription = "Enable UPI suggestions" })
    }
    if(config != null) Text("Turning this off clears pending suggestions. Saved expenses stay in History.",
        style = MaterialTheme.typography.bodySmall)
    if(allowed || config != null) TextButton({ openAccess() }) { Text("Manage notification access") }
    if(unavailable) Text("Open Android Settings and search for Notification access.")
    if(setup) AlertDialog(onDismissRequest = { setup = false },title = { Text("Review UPI payments") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Android notification access can expose all alerts, including private messages and codes. Kanakk reads payment text only from the app you choose. It keeps suggestions locally and never sends money.")
                Text("Only recognized English payment alerts appear. Your totals change only after confirmation.",
                    Modifier.padding(vertical = 10.dp),style = MaterialTheme.typography.bodyMedium)
                paymentApps.forEach { (id,label) ->
                    Row(Modifier.fillMaxWidth().clickable { selected = id },verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == id,{ selected = id })
                        Text(label)
                    }
                }
                if(!allowed) Text("Allow notification access for Kanakk, then return here and tap Enable.")
                if(unavailable) Text("Search Android Settings for Notification access.")
            }
        },dismissButton = { TextButton({ setup = false }) { Text("Cancel") } },
        confirmButton = { Button({
            if(!context.hasUpiAccess()) { allowed = false; openAccess() }
            else selected?.let { source -> vm.write { vm.upi.change(source); setup = false } }
        },enabled = selected != null && !busy) { Text(if(allowed) "Enable" else "Open access settings") } })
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
