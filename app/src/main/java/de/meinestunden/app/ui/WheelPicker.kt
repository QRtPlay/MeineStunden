package de.meinestunden.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.meinestunden.app.R
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

fun formatClockTime(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return String.format(Locale.getDefault(), "%02d:%02d", h, m)
}

@Composable
fun TimeTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cd = "$label $value"
    OutlinedCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics {
                role = Role.Button
                contentDescription = cd
            },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_clock),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun centeredIndex(
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    visibleItems: List<androidx.compose.foundation.lazy.LazyListItemInfo>
): Int? {
    if (visibleItems.isEmpty()) return null
    val viewportCenter = viewportStartOffset + (viewportEndOffset - viewportStartOffset) / 2
    return visibleItems.minByOrNull { item ->
        kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
    }?.index
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 48.dp
    val visibleItemsCount = 5
    val viewportHeight = itemHeight * visibleItemsCount
    val contentPadding = (viewportHeight - itemHeight) / 2

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0)
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices) {
            listState.scrollToItem(selectedIndex, 0)
        }
    }

    val centralIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            centeredIndex(layoutInfo.viewportStartOffset, layoutInfo.viewportEndOffset, layoutInfo.visibleItemsInfo) ?: selectedIndex
        }
    }

    LaunchedEffect(centralIndex) {
        if (centralIndex in items.indices && centralIndex != selectedIndex) {
            onSelected(centralIndex)
        }
    }

    Box(
        modifier = modifier
            .height(viewportHeight)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val barTop = size.height / 2 - itemHeight.toPx() / 2
                drawRect(
                    color = Color.LightGray.copy(alpha = 0.25f),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, barTop),
                    size = androidx.compose.ui.geometry.Size(size.width, itemHeight.toPx())
                )
                drawLine(
                    color = Color.Gray.copy(alpha = 0.5f),
                    start = androidx.compose.ui.geometry.Offset(0f, barTop),
                    end = androidx.compose.ui.geometry.Offset(size.width, barTop),
                    strokeWidth = 1f
                )
                drawLine(
                    color = Color.Gray.copy(alpha = 0.5f),
                    start = androidx.compose.ui.geometry.Offset(0f, barTop + itemHeight.toPx()),
                    end = androidx.compose.ui.geometry.Offset(size.width, barTop + itemHeight.toPx()),
                    strokeWidth = 1f
                )

                val fadeBrush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.25f to Color.Black,
                    0.75f to Color.Black,
                    1.0f to Color.Transparent
                )
                drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
            }
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = contentPadding),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items.size) { index ->
                val isSelected = index == centralIndex
                val distance = kotlin.math.abs(index - (centralIndex.takeIf { it >= 0 } ?: selectedIndex))
                val alpha = when (distance) {
                    0 -> 1.0f
                    1 -> 0.6f
                    else -> 0.3f
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable {
                            coroutineScope.launch {
                                listState.animateScrollToItem(index)
                            }
                        }
                        .semantics {
                            contentDescription = items[index]
                            if (isSelected) {
                                stateDescription = "selected"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[index],
                        style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                    )
                }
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

    LaunchedEffect(currentYear, currentMonth) {
        val maxDay = YearMonth.of(currentYear, currentMonth).lengthOfMonth()
        if (selectedDayIndex >= maxDay) {
            selectedDayIndex = maxDay - 1
        }
    }

    val coroutineScope = rememberCoroutineScope()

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
                    coroutineScope.launch {
                        val y = years[selectedYearIndex].toInt()
                        val m = selectedMonthIndex + 1
                        val maxD = YearMonth.of(y, m).lengthOfMonth()
                        val d = (selectedDayIndex + 1).coerceIn(1, maxD)
                        val chosen = LocalDate.of(y, m, d)
                        if (!chosen.isAfter(now)) {
                            onConfirm(chosen)
                        }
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
