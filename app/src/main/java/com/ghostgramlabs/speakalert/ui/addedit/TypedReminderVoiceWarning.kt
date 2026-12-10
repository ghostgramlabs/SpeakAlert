package com.ghostgramlabs.speakalert.ui.addedit

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ghostgramlabs.speakalert.R
import com.ghostgramlabs.speakalert.util.TtsLanguageSupport
import com.ghostgramlabs.speakalert.util.TtsVoiceCheck
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Warns, while a typed reminder is being written, when this phone cannot read it aloud: no voice
 * for the text's language, or no text-to-speech engine at all (common on budget phones). Without
 * this the reminder would only sound the alarm tone and the user would not know why. Shows
 * nothing while checking or when the voice works.
 *
 * The check runs only when the language the text would be read in changes, and again whenever
 * the screen resumes, so it clears after the user downloads the voice.
 */
@Composable
fun TypedReminderVoiceWarning(text: String, ttsLanguageMode: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // The same choice of language the playback service makes for this text.
    val locale = remember(text, ttsLanguageMode) {
        val detected = if (ttsLanguageMode == 0) TtsLanguageSupport.detectLocale(text) else null
        TtsLanguageSupport.candidateLocales(ttsLanguageMode, detected, Locale.getDefault()).firstOrNull()
            ?: Locale.getDefault()
    }
    // Kept with the language it was checked for, so a stale answer never shows for new text.
    var checked by remember { mutableStateOf<Pair<Locale, TtsVoiceCheck.Result>?>(null) }
    var run by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) run++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(locale, run) {
        delay(CHECK_DELAY_MS) // Let typing settle before starting an engine.
        checked = locale to TtsVoiceCheck.check(context, locale)
    }

    val result = checked?.takeIf { it.first == locale }?.second ?: return
    val status = result.status
    if (status == TtsVoiceCheck.Status.WORKING || status == TtsVoiceCheck.Status.ALTERNATIVE_VOICE) return
    val noEngine = status == TtsVoiceCheck.Status.NO_ENGINE
    val languageName = locale.getDisplayLanguage(Locale.getDefault()).ifBlank { locale.toLanguageTag() }

    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth().testTag("typed_voice_warning")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (noEngine) stringResource(R.string.ae_voice_no_engine)
                    else stringResource(R.string.ae_voice_missing, languageName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            OutlinedButton(
                onClick = {
                    val opened = if (noEngine) openSpeechEngineStorePage(context)
                    else TtsVoiceCheck.openVoiceDownload(context, result.enginePackage)
                    if (!opened) {
                        Toast.makeText(context, R.string.set_voice_settings_unavailable, Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(stringResource(if (noEngine) R.string.ae_voice_get_engine else R.string.set_voice_download))
            }
        }
    }
}

/** Google's free speech engine on Play, else the phone's text-to-speech settings. */
private fun openSpeechEngineStorePage(context: android.content.Context): Boolean {
    val candidates = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GOOGLE_TTS_PACKAGE")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$GOOGLE_TTS_PACKAGE")),
        Intent("com.android.settings.TTS_SETTINGS")
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
    }
    return false
}

private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
private const val CHECK_DELAY_MS = 800L
