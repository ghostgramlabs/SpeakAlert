package com.ghostgramlabs.speakalert.ui.components

import com.ghostgramlabs.speakalert.util.tapSounds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.ghostgramlabs.speakalert.util.TimeEntryPreferences
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ghostgramlabs.speakalert.R

/**
 * The app's one time picker dialog.
 *
 * Every caller used to build its own `AlertDialog(text = { TimePicker(...) })`. That slot is
 * height-constrained and scrolled by AlertDialog, while the Material clock dial demands a fixed
 * minimum: where the two disagree the dial's internal weighted rows are asked to share a negative
 * amount of space, and Compose crashes measuring it - `Cannot round NaN value`, reported from
 * Android 8.1 hardware in the field. Hosting the picker in a plain Dialog gives it the room it
 * asks for instead of squeezing it.
 *
 * The dial's numbers sit close together and are easy to mis-tap, so a button under the picker
 * switches to scroll wheels ([WheelTimePicker]), which snap to exact values. The mode last
 * switched to is remembered ([TimeEntryPreferences]). Where the window is too short for the dial
 * (landscape, split screen, a small phone) the wheels are the only mode. Material's own
 * [TimeInput] text fields are not used: tapping a filled field did not select it, so digits were
 * ignored, Backspace jumped to the other field, and minute 60 silently became 0.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    is24Hour: Boolean,
    title: String = stringResource(R.string.dtp_pick_time),
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    // False where the clock is the platform dialog (locales with their own digits, which the
    // Material dial cannot show): the wheels only, and the switch button calls [onSwitchToClock].
    allowDial: Boolean = true,
    onSwitchToClock: (() -> Unit)? = null,
) {
    val configuration = LocalConfiguration.current
    // The dial plus this dialog's title and buttons need roughly this much height.
    val tallEnoughForDial = allowDial && configuration.screenHeightDp >= MIN_DIAL_HEIGHT_DP
    val context = LocalContext.current
    var preferWheel by rememberSaveable { mutableStateOf(TimeEntryPreferences.prefersWheel(context)) }
    val showDial = tallEnoughForDial && !preferWheel

    // The chosen time, the one source of truth. The dial keeps its own state, created from this
    // whenever the dial appears and copied back on every move, so the time carries over when the
    // mode switches and when the screen rotates (landscape shows only the wheels).
    var hour by rememberSaveable { mutableIntStateOf(initialHour) }
    var minute by rememberSaveable { mutableIntStateOf(initialMinute) }
    val dialState = remember(showDial) { TimePickerState(hour, minute, is24Hour) }
    if (showDial) {
        LaunchedEffect(dialState) {
            snapshotFlow { dialState.hour to dialState.minute }.collect { (h, m) ->
                hour = h
                minute = m
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            // Capped at Material's dialog width. Uncapped, the wheels' full-width band stretches
            // the dialog to the display's width, and in landscape on a phone with a camera hole
            // Android shifts that window clear of the hole, pushing its far edge off screen.
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).tapSounds()
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(20.dp))

                if (showDial) {
                    TimePicker(state = dialState)
                } else {
                    WheelTimePicker(
                        hour = hour,
                        minute = minute,
                        is24Hour = is24Hour,
                        onChange = { h, m -> hour = h; minute = m },
                        visibleRows = if (configuration.screenHeightDp >= MIN_FIVE_ROW_HEIGHT_DP) 5 else 3,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                // A full-width button with words, not a bare icon, so the switch is easy to find
                // and understand. Where the dial cannot fit, the wheels are the only mode.
                if (tallEnoughForDial || onSwitchToClock != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            if (onSwitchToClock != null) {
                                onSwitchToClock()
                                return@OutlinedButton
                            }
                            preferWheel = showDial
                            TimeEntryPreferences.setPrefersWheel(context, preferWheel)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = if (showDial) Icons.Outlined.UnfoldMore else Icons.Outlined.Schedule,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (showDial) R.string.dtp_switch_to_wheel else R.string.dtp_switch_to_clock
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(hour, minute) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}

/** Dial (256dp) plus this dialog's title, padding, mode switch and buttons, with room to spare. */
private const val MIN_DIAL_HEIGHT_DP = 600

/** Five wheel rows (260dp) plus title and buttons; below this the wheels show three rows. */
private const val MIN_FIVE_ROW_HEIGHT_DP = 440
