package de.meinestunden.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.meinestunden.app.R
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TimeWheelDialog(
    initialMinutes: Int,
    title: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialH = (initialMinutes / 60).coerceIn(0, 23)
    val initialM = (initialMinutes % 60).coerceIn(0, 59)

    val hours = (0..23).map { String.format(Locale.GERMANY, "%02d", it) }
    val minutes = (0..59).map { String.format(Locale.GERMANY, "%02d", it) }

    var selectedHourIndex by remember { mutableStateOf(initialH) }
    var selectedMinuteIndex by remember { mutableStateOf(initialM) }
    val coroutineScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    WheelPicker(
                        items = hours,
                        selectedIndex = selectedHourIndex,
                        onSelected = { selectedHourIndex = it }
                    )
                }
                Text(
                    text = ":",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    WheelPicker(
                        items = minutes,
                        selectedIndex = selectedMinuteIndex,
                        onSelected = { selectedMinuteIndex = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    coroutineScope.launch {
                        val h = selectedHourIndex.coerceIn(0, 23)
                        val m = selectedMinuteIndex.coerceIn(0, 59)
                        onConfirm(h * 60 + m)
                    }
                }
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun BreakWheelDialog(
    initialBreakMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val baseSteps = (0..90 step 5).toMutableList()
    if (!baseSteps.contains(initialBreakMinutes)) {
        baseSteps.add(initialBreakMinutes)
        baseSteps.sort()
    }

    val breakItems = baseSteps.map { stringResource(R.string.break_minute_unit, it) }
    var selectedIndex by remember { mutableStateOf(baseSteps.indexOf(initialBreakMinutes).coerceAtLeast(0)) }
    val coroutineScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.break_minutes)) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    WheelPicker(
                        items = breakItems,
                        selectedIndex = selectedIndex,
                        onSelected = { selectedIndex = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    coroutineScope.launch {
                        val index = selectedIndex.coerceIn(0, baseSteps.size - 1)
                        onConfirm(baseSteps[index])
                    }
                }
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
