@file:OptIn(ExperimentalMaterial3Api::class)

package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.widgets.MiuixDialog
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.aryun.cloudmusic.player.PlayerController
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private fun nextStopTime(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
    val time = LocalTime.of(hour, minute)
    val today = now.with(time)
    return if (today.isAfter(now)) today else now.plusDays(1).with(time)
}

@Composable
internal fun SleepTimerDialog(
    onDismiss: () -> Unit,
    deadlineMs: Long = PlayerController.sleepTimerDeadlineMs,
    onSchedule: (Long) -> Unit = PlayerController::scheduleSleepTimer,
) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = ZonedDateTime.now()
        }
    }
    val initial = remember {
        if (deadlineMs > now.toInstant().toEpochMilli()) Instant.ofEpochMilli(deadlineMs).atZone(now.zone)
        else now.plusMinutes(30)
    }
    val clock = rememberTimePickerState(initial.hour, initial.minute, is24Hour = false)
    val hours = rememberLazyListState()
    val minutes = rememberLazyListState(30)
    var atTime by rememberSaveable { mutableStateOf(false) }
    var keyboard by rememberSaveable { mutableStateOf(false) }
    val duration by remember { derivedStateOf { hours.centerValue * 60 + minutes.centerValue } }
    val target = if (atTime) nextStopTime(now, clock.hour, clock.minute) else now.plusMinutes(duration.toLong())
    val remaining = (deadlineMs - now.toInstant().toEpochMilli() + 999L) / 1000L
    val colors = MaterialTheme.colorScheme
    val format = remember { DateTimeFormatter.ofPattern("HH:mm") }
    fun schedule(deadline: Long) {
        onSchedule(deadline)
        onDismiss()
    }

    if (AppTheme.miuix) {
        var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
        var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
        var durationMinutes by rememberSaveable { mutableIntStateOf(30) }
        val end = if (atTime) nextStopTime(now, hour, minute) else now.plusMinutes(durationMinutes.toLong())
        MiuixDialog(onDismiss) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.pl_sleep_timer), style = MaterialTheme.typography.titleLarge)
                if (remaining > 0) {
                    val left = "%02d:%02d:%02d".format(remaining / 3600, remaining / 60 % 60, remaining % 60)
                    Text(stringResource(R.string.live_sleep_remaining, left))
                    TextButton(onClick = { schedule(0L) }) {
                        Text(stringResource(R.string.pl_sleep_timer_off), color = colors.error)
                    }
                }
                ChoiceStrip(
                    listOf(stringResource(R.string.sleep_duration), stringResource(R.string.sleep_clock)),
                    if (atTime) 1 else 0, { atTime = it == 1 },
                )
                key(atTime) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NumberPicker(
                            if (atTime) hour else durationMinutes / 60,
                            { if (atTime) hour = it else durationMinutes = it * 60 + durationMinutes % 60 },
                            Modifier.weight(1f), range = 0..23, visibleItemCount = 3,
                            label = { it.toString().padStart(2, '0') },
                        )
                        Text(":", style = MaterialTheme.typography.headlineMedium)
                        NumberPicker(
                            if (atTime) minute else durationMinutes % 60,
                            { if (atTime) minute = it else durationMinutes = durationMinutes / 60 * 60 + it },
                            Modifier.weight(1f), range = 0..59, visibleItemCount = 3,
                            label = { it.toString().padStart(2, '0') },
                        )
                    }
                }
                if (!atTime) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(15, 30, 60, 90, 120).forEach { value ->
                        FilledTonalButton(
                            onClick = { schedule(System.currentTimeMillis() + value * 60_000L) },
                            modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp),
                        ) { Text("${value}m", style = MaterialTheme.typography.bodySmall) }
                    }
                }
                val valid = atTime || durationMinutes > 0
                Text(
                    if (valid) stringResource(
                        if (end.toLocalDate() == now.toLocalDate()) R.string.sleep_today else R.string.sleep_tomorrow,
                        end.format(format),
                    ) else stringResource(R.string.sleep_zero),
                    color = if (valid) colors.primary else colors.error,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onDismiss, Modifier.weight(1f)) { Text(stringResource(R.string.pl_cancel)) }
                    Button(
                        onClick = {
                            schedule(if (atTime) nextStopTime(ZonedDateTime.now(), hour, minute).toInstant().toEpochMilli()
                            else System.currentTimeMillis() + durationMinutes * 60_000L)
                        },
                        enabled = valid, modifier = Modifier.weight(1f),
                    ) { Text(stringResource(android.R.string.ok)) }
                }
            }
        }
        return
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 360.dp).fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = colors.surfaceContainerHigh,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.pl_sleep_timer), style = MaterialTheme.typography.titleLarge)
                if (remaining > 0) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val left = "%02d:%02d:%02d".format(remaining / 3600, remaining / 60 % 60, remaining % 60)
                        Text(stringResource(R.string.live_sleep_remaining, left), Modifier.weight(1f))
                        TextButton(onClick = { schedule(0L) }) {
                            Text(stringResource(R.string.pl_sleep_timer_off), color = colors.error)
                        }
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(R.string.sleep_duration, R.string.sleep_clock).forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = atTime == (index == 1),
                            onClick = { atTime = index == 1 },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(stringResource(label)) }
                    }
                }
                if (atTime) {
                    val pickerColors = TimePickerDefaults.colors(
                        clockDialColor = colors.surfaceContainerLowest,
                        timeSelectorSelectedContainerColor = colors.primaryContainer,
                        timeSelectorSelectedContentColor = colors.onPrimaryContainer,
                        timeSelectorUnselectedContainerColor = colors.surfaceContainerLowest,
                        periodSelectorSelectedContainerColor = colors.primaryContainer,
                        periodSelectorUnselectedContainerColor = colors.surfaceContainerLowest,
                        periodSelectorBorderColor = colors.surfaceContainerHigh,
                    )
                    if (keyboard) {
                        TimeInput(clock, colors = pickerColors)
                    } else {
                        TimePicker(clock, colors = pickerColors, layoutType = TimePickerLayoutType.Vertical)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DurationWheel(hours, 24, stringResource(R.string.sleep_hours), Modifier.weight(1f))
                        Text(":", Modifier.padding(start = 6.dp, end = 6.dp, bottom = 30.dp), style = MaterialTheme.typography.displayMedium)
                        DurationWheel(minutes, 60, stringResource(R.string.sleep_minutes), Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(15, 30, 60, 90, 120).forEach { value ->
                            FilledTonalButton(
                                onClick = { schedule(System.currentTimeMillis() + value * 60_000L) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                val label = stringResource(R.string.pl_sleep_timer_minutes, value)
                                Text("${value}m", Modifier.semantics { contentDescription = label })
                            }
                        }
                    }
                }
                val valid = if (atTime) !keyboard || clock.isInputValid else duration > 0
                Text(
                    if (!valid) stringResource(if (atTime) R.string.sleep_invalid else R.string.sleep_zero)
                    else stringResource(
                        if (target.toLocalDate() == now.toLocalDate()) R.string.sleep_today else R.string.sleep_tomorrow,
                        target.format(format),
                    ),
                    color = if (valid) colors.primary else colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (atTime) {
                        IconButton(onClick = { keyboard = !keyboard }) {
                            Icon(
                                if (keyboard) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                                stringResource(if (keyboard) R.string.sleep_dial else R.string.sleep_keyboard),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) }
                    Button(
                        enabled = valid && (atTime || !hours.isScrollInProgress && !minutes.isScrollInProgress),
                        onClick = {
                            val deadline = if (atTime) {
                                nextStopTime(ZonedDateTime.now(), clock.hour, clock.minute).toInstant().toEpochMilli()
                            } else {
                                System.currentTimeMillis() + duration * 60_000L
                            }
                            schedule(deadline)
                        },
                    ) { Text(stringResource(android.R.string.ok)) }
                }
            }
        }
    }
}

private val LazyListState.centerValue: Int
    get() {
        val itemSize = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return firstVisibleItemIndex
        return firstVisibleItemIndex + if (firstVisibleItemScrollOffset * 2 >= itemSize) 1 else 0
    }

@Composable
private fun DurationWheel(state: LazyListState, count: Int, label: String, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val selected by remember(state) { derivedStateOf { state.centerValue } }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .semantics { contentDescription = label },
            state = state,
            contentPadding = PaddingValues(vertical = 56.dp),
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(count) { value ->
                val active = selected == value
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clickable { scope.launch { state.animateScrollToItem(value) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        value.toString().padStart(2, '0'),
                        fontSize = if (active) 48.sp else 32.sp,
                        lineHeight = 52.sp,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
        Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}
