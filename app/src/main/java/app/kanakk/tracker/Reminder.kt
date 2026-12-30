package app.kanakk.tracker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private val enabledKey = booleanPreferencesKey("reminderEnabled")
private val timeKey = intPreferencesKey("reminderMinute")
private val sentKey = longPreferencesKey("reminderLastDay")
private const val DEFAULT_TIME = 21 * 60
private const val CHANNEL = "daily-expenses"
private const val NOTICE = 2100
private val scheduleLock = Mutex()

private fun Context.canNotify(): Boolean {
    val manager = getSystemService(NotificationManager::class.java)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE &&
        (Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
}

private fun schedule(context: Context, minute: Int, last: Long?) {
    val now = ZonedDateTime.now()
    val target = nextReminder(now, minute, last)
    val request = OneTimeWorkRequestBuilder<DailyWorker>()
        .setInitialDelay(Duration.between(now, target).toMillis().coerceAtLeast(1), TimeUnit.MILLISECONDS)
        .setInputData(workDataOf("target" to target.toInstant().toEpochMilli()))
        .addTag(CHANNEL).build()
    WorkManager.getInstance(context).enqueueUniqueWork("$CHANNEL-${target.toInstant().toEpochMilli()}",
        ExistingWorkPolicy.KEEP, request)
}

suspend fun resetReminder(context: Context, enabled: Boolean? = null, minute: Int? = null) {
    scheduleLock.withLock {
        val settings = context.preferences.edit {
            if (enabled != null) it[enabledKey] = enabled
            if (minute != null) it[timeKey] = minute
        }
        val active = settings[enabledKey] == true
        if (!active && enabled == null) return@withLock
        WorkManager.getInstance(context).cancelAllWorkByTag(CHANNEL)
        if (active) schedule(context, settings[timeKey] ?: DEFAULT_TIME, settings[sentKey])
        else context.getSystemService(NotificationManager::class.java).cancel(NOTICE)
    }
}

class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = scheduleLock.withLock {
        val context = applicationContext
        val settings = context.preferences.data.first()
        if (settings[enabledKey] != true) return@withLock Result.success()
        val now = ZonedDateTime.now()
        val day = now.toLocalDate()
        val minute = settings[timeKey] ?: DEFAULT_TIME
        val expected = day.atTime(minute / 60, minute % 60).atZone(now.zone)
        val target = inputData.getLong("target", -1L)
        val delivered = settings[sentKey]
        if (expected.toInstant().toEpochMilli() != target || delivered == day.toEpochDay()) {
            schedule(context, minute, delivered)
            return@withLock Result.success()
        }
        if (now.isBefore(expected)) return@withLock Result.retry()
        schedule(context, minute, day.toEpochDay())
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT))
        if (context.canNotify()) {
            val open = PendingIntent.getActivity(context, NOTICE, Intent(context, QuickEntryActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle("Any expenses to add?")
                .setContentText("Tap to record a purchase in Kanakk.")
                .setAutoCancel(true).setOnlyAlertOnce(true).setContentIntent(open).build()
            context.preferences.edit { it[sentKey] = day.toEpochDay() }
            try { manager.notify(NOTICE, notification) } catch (_: SecurityException) { /* Permission revoked. */ }
        }
        Result.success()
    }
}

class ClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { resetReminder(context.applicationContext) } finally { pending.finish() }
        }
    }
}

@Composable
fun ReminderSettings(vm: Tracker, busy: Boolean) {
    val context = LocalContext.current
    val prefs by context.applicationContext.preferences.data.collectAsStateWithLifecycle(emptyPreferences())
    val minute = prefs[timeKey] ?: DEFAULT_TIME
    val active = prefs[enabledKey] == true
    var denied by remember { mutableStateOf(false) }
    fun setEnabled(value: Boolean) {
        denied = value && !context.canNotify()
        if (!denied) vm.write { resetReminder(context.applicationContext, enabled = value) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) setEnabled(true) else denied = true
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daily reminder", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(checked = active, enabled = !busy, onCheckedChange = { on ->
                if (on && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else setEnabled(on)
            })
        }
        Text("Tap the notification to add an expense. Android may delay delivery to save power.")
        OutlinedButton({
            TimePickerDialog(context, { _, h, m ->
                vm.write { resetReminder(context.applicationContext, minute = h * 60 + m) }
            }, minute / 60, minute % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
        }, enabled = !busy) {
            Text("Reminder time · " + LocalTime.of(minute / 60, minute % 60)
                .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)))
        }
        if (denied || (active && !context.canNotify())) {
            TextButton({
                context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                denied = false
            }) { Text("Allow notifications in Android settings") }
        }
    }
}
