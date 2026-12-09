package com.ghostgramlabs.speakalert.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ghostgramlabs.speakalert.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt

private val ItemHeight = 52.dp
private val ColumnWidth = 84.dp

/** Hour and minute wheels repeat this many times so they feel endless in both directions. */
private const val LOOP_REPEATS = 1000

/**
 * Time picker made of scroll wheels: hour, minute and, for 12-hour time, AM/PM. Each wheel snaps
 * to the row in the highlighted band, so there is no way to land between values or type one out
 * of range, which the clock dial's close-set numbers and the text fields both allowed.
 *
 * [hour] is 0-23 whatever the display format. [visibleRows] is 5 normally and 3 where the window
 * is short. Numbers use the locale's own digits (Arabic-Indic, Bengali and so on).
 */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    onChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleRows: Int = 5,
) {
    val locale = LocalConfiguration.current.locales[0]
    val amPm = remember(locale) { DateFormatSymbols.getInstance(locale).amPmStrings }
    val oneDigit = remember(locale) { NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false } }
    val twoDigits = remember(locale) {
        NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false; minimumIntegerDigits = 2 }
    }
    // Japanese, Korean and Chinese put AM/PM before the hour ("午前 10:07").
    val amPmFirst = remember(locale) {
        android.text.format.DateFormat.getBestDateTimePattern(locale, "hm").trimStart().startsWith("a")
    }
    val currentHour by rememberUpdatedState(hour)
    val currentMinute by rememberUpdatedState(minute)
    val currentOnChange by rememberUpdatedState(onChange)

    val hourLabel = pluralStringResource(R.plurals.unit_hours, 1)
    val minuteLabel = pluralStringResource(R.plurals.unit_minutes, 1)
    val amPmLabel = stringResource(R.string.dtp_am_pm)

    Box(modifier = modifier.height(ItemHeight * visibleRows), contentAlignment = Alignment.Center) {
        // The band marking the chosen row, behind all the wheels.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ItemHeight)
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    RoundedCornerShape(14.dp)
                )
        )
        // Time reads hour:minute left to right in every locale this picker serves.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val amPmWheel: @Composable () -> Unit = {
                    if (!is24Hour) {
                        WheelColumn(
                            count = 2,
                            selected = if (hour >= 12) 1 else 0,
                            looping = false,
                            label = { amPm[it] },
                            a11yLabel = amPmLabel,
                            visibleRows = visibleRows,
                            onSelected = { pm ->
                                val h = currentHour % 12 + if (pm == 1) 12 else 0
                                if (h != currentHour) currentOnChange(h, currentMinute)
                            }
                        )
                    }
                }
                if (amPmFirst) amPmWheel()
                WheelColumn(
                    count = if (is24Hour) 24 else 12,
                    // 12-hour rows are 1..12: row 0 is "12", which is hour 0 or 12.
                    selected = if (is24Hour) hour else hour % 12,
                    looping = true,
                    label = { row ->
                        if (is24Hour) twoDigits.format(row.toLong())
                        else oneDigit.format((if (row == 0) 12 else row).toLong())
                    },
                    a11yLabel = hourLabel,
                    visibleRows = visibleRows,
                    onSelected = { row ->
                        val h = if (is24Hour) row else row + if (currentHour >= 12) 12 else 0
                        if (h != currentHour) currentOnChange(h, currentMinute)
                    }
                )
                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                WheelColumn(
                    count = 60,
                    selected = minute,
                    looping = true,
                    label = { twoDigits.format(it.toLong()) },
                    a11yLabel = minuteLabel,
                    visibleRows = visibleRows,
                    onSelected = { m -> if (m != currentMinute) currentOnChange(currentHour, m) }
                )
                if (!amPmFirst) amPmWheel()
            }
        }
    }
}

/**
 * One wheel. Rows snap so one always sits in the band; tapping a row scrolls it there. For
 * TalkBack the wheel is a single adjustable control announcing its label and current value,
 * rather than dozens of separate rows.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelColumn(
    count: Int,
    selected: Int,
    looping: Boolean,
    label: (Int) -> String,
    a11yLabel: String,
    visibleRows: Int,
    onSelected: (Int) -> Unit,
    width: Dp = ColumnWidth,
) {
    val total = if (looping) count * LOOP_REPEATS else count
    val startIndex = if (looping) count * (LOOP_REPEATS / 2) + selected else selected
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val currentOnSelected by rememberUpdatedState(onSelected)

    // The row whose centre is nearest the middle of the wheel.
    val centred by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
                ?: listState.firstVisibleItemIndex
        }
    }
    LaunchedEffect(listState, count) {
        snapshotFlow { centred % count }
            .distinctUntilChanged()
            .drop(1)
            .collect { value ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                currentOnSelected(value)
            }
    }

    val value = centred % count
    val valueText = label(value)
    val padding = ItemHeight * (visibleRows / 2)
    LazyColumn(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState),
        contentPadding = PaddingValues(vertical = padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = a11yLabel
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value.toFloat(),
                    range = 0f..(count - 1).toFloat(),
                    steps = (count - 2).coerceAtLeast(0)
                )
                setProgress { target ->
                    val step = target.roundToInt().coerceIn(0, count - 1) - value
                    if (step != 0) scope.launch { listState.animateScrollToItem(centred + step) }
                    true
                }
            }
    ) {
        items(total) { index ->
            val distance = abs(index - centred)
            Box(
                modifier = Modifier
                    .height(ItemHeight)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { scope.launch { listState.animateScrollToItem(index) } },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(index % count),
                    style = if (distance == 0) MaterialTheme.typography.headlineMedium
                    else MaterialTheme.typography.titleLarge,
                    fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = when (distance) { 0 -> 1f; 1 -> 0.55f; else -> 0.25f }
                    )
                )
            }
        }
    }
}
