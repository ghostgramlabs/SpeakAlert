package com.ghostgramlabs.speakalert.ui.settings

import com.ghostgramlabs.speakalert.util.tapSounds
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.ghostgramlabs.speakalert.VoiceReminderApp
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ghostgramlabs.speakalert.R
import com.ghostgramlabs.speakalert.util.APP_DISPLAY_NAME

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpDialog(
    onDismiss: () -> Unit,
    onOpenSettings: (() -> Unit)? = null
) {
    var showQuickStart by rememberSaveable { mutableStateOf(false) }
    if (showQuickStart) {
        QuickStartGuide(
            onDismiss = { showQuickStart = false },
            onOpenSettings = {
                // In Settings already, closing Help reveals it; Home supplies navigation.
                onDismiss()
                onOpenSettings?.invoke()
            }
        )
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.tapSounds()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.92f)
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.set_app_guide),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.help_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showQuickStart = true },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Text(stringResource(R.string.quick_title), textAlign = TextAlign.Center)
                }
                OutlinedButton(
                    onClick = {
                        // Arms both tours: Home's (the add button) shows as soon as Help closes on
                        // Home, and the Add Reminder tour follows when that button is tapped.
                        scope.launch {
                            val settings = (context.applicationContext as VoiceReminderApp).container
                                .settingsRepository
                            settings.setHomeTourShown(false)
                            settings.setAddReminderTourShown(false)
                        }
                        Toast.makeText(context, context.getString(R.string.tour_replay_toast), Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Text(stringResource(R.string.tour_replay), textAlign = TextAlign.Center)
                }
            }

            val questions = helpQuestions()
            // One answer open at a time keeps the sheet short; -1 means all closed.
            var expanded by rememberSaveable { mutableIntStateOf(-1) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                questions.forEachIndexed { index, (title, body) ->
                    HelpQuestion(
                        title = title,
                        body = body,
                        expanded = expanded == index,
                        onToggle = { expanded = if (expanded == index) -1 else index }
                    )
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    }
}

/** The questions in the order people tend to need them, with answers built from the app's own labels. */
@Composable
private fun helpQuestions(): List<Pair<String, String>> {
    val done = stringResource(R.string.notif_action_done)
    // Settings section names are passed in so every answer points at the label actually on screen.
    val ringing = stringResource(R.string.set_section_ringing)
    return listOf(
        stringResource(R.string.help_q1_title) to
            stringResource(R.string.help_q1_body, stringResource(R.string.ae_save_reminder)),
        stringResource(R.string.help_q2_title) to stringResource(
            R.string.help_q2_body,
            done,
            stringResource(R.string.notif_action_snooze),
            stringResource(R.string.notif_action_silence),
            stringResource(R.string.notif_action_play)
        ),
        stringResource(R.string.help_q3_title) to
            stringResource(R.string.help_q3_body, done, ringing),
        stringResource(R.string.help_q4_title) to stringResource(
            R.string.help_q4_body,
            stringResource(R.string.set_section_check),
            stringResource(R.string.set_tone_only),
            stringResource(R.string.home_filter_missed),
            ringing
        ),
        stringResource(R.string.help_q5_title) to
            stringResource(R.string.help_q5_body, stringResource(R.string.home_pause_resume)),
        stringResource(R.string.help_q6_title) to stringResource(
            R.string.help_q6_body,
            ringing,
            stringResource(R.string.set_strong_vibration),
            stringResource(R.string.set_flash_alert),
            stringResource(R.string.set_private),
            stringResource(R.string.set_reminder_form),
            stringResource(R.string.set_experimental_voice_enhancement),
            stringResource(R.string.set_appearance),
            stringResource(R.string.set_tap_sounds)
        ),
        stringResource(R.string.help_q7_title) to stringResource(
            R.string.help_q7_body,
            stringResource(R.string.set_section_backup),
            stringResource(R.string.set_backup_export),
            stringResource(R.string.set_backup_import)
        ),
        stringResource(R.string.help_q8_title) to stringResource(
            R.string.help_q8_body,
            APP_DISPLAY_NAME,
            stringResource(R.string.set_reminder_form)
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun HelpQuestion(title: String, body: String, expanded: Boolean, onToggle: () -> Unit) {
    // An answer opened near the bottom would otherwise unfold out of sight.
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(300)
            bringIntoView.bringIntoView()
        }
    }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            if (expanded) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}
