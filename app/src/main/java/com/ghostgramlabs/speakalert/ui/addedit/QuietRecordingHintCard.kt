package com.ghostgramlabs.speakalert.ui.addedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ghostgramlabs.speakalert.R

/**
 * Shown under a new recording while voice enhancement is off: a stronger note when the take came
 * out quiet, otherwise a tip that the option exists (until "Don't show again"). It names the
 * setting and where it lives, and turns it on in place so the reminder being written is not lost
 * by leaving the screen. The take already recorded stays as it is; the next one is enhanced.
 */
@Composable
fun QuietRecordingHintCard(
    hint: QuietRecordingHint,
    onTurnOn: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = hint == QuietRecordingHint.ENABLED
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quiet_recording_hint")
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    when (hint) {
                        QuietRecordingHint.ENABLED -> Icons.Filled.CheckCircle
                        QuietRecordingHint.SUGGEST -> Icons.Filled.VolumeDown
                        QuietRecordingHint.TIP -> Icons.Filled.Lightbulb
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                // The setting and its place are named with the same strings Settings shows, so
                // the directions always match what the user will find there.
                val settings = stringResource(R.string.home_cd_settings)
                val section = stringResource(R.string.set_reminder_form)
                Text(
                    text = if (enabled) {
                        stringResource(R.string.ae_quiet_enabled, settings, section)
                    } else {
                        stringResource(
                            if (hint == QuietRecordingHint.TIP) R.string.ae_voice_tip else R.string.ae_quiet_suggest,
                            stringResource(R.string.set_experimental_voice_enhancement),
                            settings,
                            section
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                // The confirmation has nothing left to decide, so a small close mark beside the
                // text replaces a whole row holding one button.
                if (enabled) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (!enabled) Row(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(
                            if (hint == QuietRecordingHint.TIP) R.string.ae_tip_dont_show else R.string.ae_quiet_not_now
                        )
                    )
                }
                Button(onClick = onTurnOn) { Text(stringResource(R.string.ae_quiet_turn_on)) }
            }
        }
    }
}

