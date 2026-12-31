package app.kanakk.tracker

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val languageKey = stringPreferencesKey("voiceLocale")

@Composable
fun VoiceLanguage(content: @Composable (String) -> Unit = {}) {
    val prefs = LocalContext.current.applicationContext.preferences
    val scope = rememberCoroutineScope()
    val locale by remember(prefs) { prefs.data.map { it[languageKey] ?: "en-IN" } }.collectAsState(null)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((code,label) in listOf("en-IN" to "English", "ml-IN" to "മലയാളം")) {
            FilterChip(locale == code, { scope.launch { prefs.edit { it[languageKey] = code } } },
                label = { Text(label) },enabled = locale != null)
        }
    }
    locale?.let { content(it) }
}

@Composable
fun VoiceDialog(cancel: () -> Unit, review: (SpokenExpense) -> Unit) {
    var message by rememberSaveable { mutableStateOf("") }
    var phrase by rememberSaveable { mutableStateOf("") }
    var listening by rememberSaveable { mutableStateOf(false) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
            phrase = heard.take(300)
            message = ""
        } else {
            message = "No speech received. Check microphone access for your speech service, try again or type."
        }
    }
    val suggestion = remember(phrase) { parseSpoken(phrase) }
    AlertDialog(onDismissRequest = cancel,
        title = { Text("Voice entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceLanguage { language ->
                    val example = if(language == "ml-IN") "ചായയ്ക്ക് ഇരുപത് രൂപ" else "Tea twenty rupees"
                    Text("Try “$example”")
                    Text("Your phone’s speech service may use the internet. Kanakk stores no audio.",
                        style = MaterialTheme.typography.bodySmall)
                    Button({
                        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
                            putExtra(RecognizerIntent.EXTRA_PROMPT,example)
                            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
                        }
                        message = ""
                        try {
                            listening = true
                            speech.launch(request)
                        } catch (_: ActivityNotFoundException) {
                            listening = false
                            message = "Speech recognition is unavailable. Type a phrase or use the keypad."
                        } catch (_: SecurityException) {
                            listening = false
                            message = "Microphone access was denied. Type a phrase or use the keypad."
                        }
                    },Modifier.fillMaxWidth(),enabled = !listening) {
                        Icon(painterResource(R.drawable.pic_mic),null)
                        Spacer(Modifier.width(8.dp))
                        Text(if(listening) "Listening…" else "Speak")
                    }
                }
                if(message.isNotBlank()) Text(message,color = MaterialTheme.colorScheme.error)
                OutlinedTextField(phrase,{ phrase = it.take(300) },label = { Text("Say or type a purchase") },
                    modifier = Modifier.fillMaxWidth(),maxLines = 3)
                if(phrase.isNotBlank()) {
                    val amount = suggestion.amount
                    Text(if(amount == null) "Amount unclear. Enter it on the keypad."
                        else "₹" + amount + " · " + (suggestion.category ?: "Choose a category"),
                        color = MaterialTheme.colorScheme.primary)
                    Text("Check the details before saving.",style = MaterialTheme.typography.bodySmall)
                }
            }
        },dismissButton = { TextButton(cancel) { Text("Cancel") } },
        confirmButton = { TextButton({
            if(phrase.isBlank()) cancel() else review(suggestion)
        }) { Text(if(phrase.isBlank()) "Use keypad" else "Review") } })
}
