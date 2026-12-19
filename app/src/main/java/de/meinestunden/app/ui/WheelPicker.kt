package de.meinestunden.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 40.dp
    val visibleItems = 5
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIndex - visibleItems / 2).coerceAtLeast(0)
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val centralIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItemsInfo = layoutInfo.visibleItemsInfo
            if (visibleItemsInfo.isEmpty()) {
                selectedIndex
            } else {
                val containerCenter = layoutInfo.viewportStartOffset + (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / 2
                val closest = visibleItemsInfo.minByOrNull { item ->
                    kotlin.math.abs((item.offset + item.size / 2) - containerCenter)
                }
                closest?.index ?: selectedIndex
            }
        }
    }

    LaunchedEffect(centralIndex) {
        if (centralIndex in items.indices && centralIndex != selectedIndex) {
            onSelected(centralIndex)
        }
    }

    Box(
        modifier = modifier
            .height(itemHeight * visibleItems)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fadeBrush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.3f to Color.Black,
                    0.7f to Color.Black,
                    1.0f to Color.Transparent
                )
                drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
            }
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(visibleItems / 2) {
                Box(modifier = Modifier.height(itemHeight))
            }
            items(items.size) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    val isSelected = index == centralIndex
                    Text(
                        text = items[index],
                        style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
            items(visibleItems / 2) {
                Box(modifier = Modifier.height(itemHeight))
            }
        }
    }
}

@Composable
fun DateWheelDialog(
    initialDate: LocalDate?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val now = LocalDate.now()
    val initial = initialDate ?: LocalDate.of(2000, 1, 1)

    val years = (1930..now.year).map { it.toString() }
    val months = (1..12).map { m ->
        java.time.Month.of(m).getDisplayName(TextStyle.FULL, Locale.GERMAN)
    }

    var selectedYearIndex by remember { mutableStateOf(years.indexOf(initial.year.toString()).coerceAtLeast(0)) }
    var selectedMonthIndex by remember { mutableStateOf(initial.monthValue - 1) }

    val currentYear = years[selectedYearIndex].toInt()
    val currentMonth = selectedMonthIndex + 1
    val daysInMonth = YearMonth.of(currentYear, currentMonth).lengthOfMonth()
    val days = (1..daysInMonth).map { it.toString() }
    var selectedDayIndex by remember { mutableStateOf((initial.dayOfMonth - 1).coerceIn(0, daysInMonth - 1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Date") },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    WheelPicker(
                        items = days,
                        selectedIndex = selectedDayIndex.coerceIn(0, days.size - 1),
                        onSelected = { selectedDayIndex = it }
                    )
                }
                Box(modifier = Modifier.weight(1.5f)) {
                    WheelPicker(
                        items = months,
                        selectedIndex = selectedMonthIndex,
                        onSelected = { selectedMonthIndex = it }
                    )
                }
                Box(modifier = Modifier.weight(1.2f)) {
                    WheelPicker(
                        items = years,
                        selectedIndex = selectedYearIndex,
                        onSelected = { selectedYearIndex = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val y = years[selectedYearIndex].toInt()
                    val m = selectedMonthIndex + 1
                    val d = (selectedDayIndex + 1).coerceIn(1, YearMonth.of(y, m).lengthOfMonth())
                    val chosen = LocalDate.of(y, m, d)
                    if (!chosen.isAfter(now)) {
                        onConfirm(chosen)
                    }
                }
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
