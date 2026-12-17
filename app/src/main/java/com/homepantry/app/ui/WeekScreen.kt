package com.homepantry.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.homepantry.app.data.PlannedWithDish
import com.homepantry.app.data.Repository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale

@Composable
fun WeekScreen(
    repo: Repository,
    onAdd: (day: Long) -> Unit,
    onOpen: (day: Long, dishId: Long) -> Unit,
    onGrocery: () -> Unit,
) {
    val start = remember { weekStart() }
    val today = remember { LocalDate.now() }
    val end = start.plusDays(6)
    val flow = remember(start) { repo.planned(start.toEpochDay(), end.toEpochDay()) }
    val planned by flow.collectAsState(emptyList())
    val toBuy by repo.toBuyCount.collectAsState(0)
    val byDay = planned.associateBy { it.day }

    val month = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    val title = if (start.month == end.month) {
        "${start.format(month)} ${start.dayOfMonth} – ${end.dayOfMonth}"
    } else {
        "${start.format(month)} ${start.dayOfMonth} – ${end.format(month)} ${end.dayOfMonth}"
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = title, subtitle = "${byDay.size} of 7 dinners planned", overline = "THIS WEEK")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (i in 0..6) {
                val date = start.plusDays(i.toLong())
                DayRow(
                    date = date,
                    meal = byDay[date.toEpochDay()],
                    isToday = date == today,
                    onAdd = { onAdd(date.toEpochDay()) },
                    onOpen = { m -> onOpen(date.toEpochDay(), m.dishId) },
                )
            }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            PrimaryButton(
                text = if (toBuy == 0) "Grocery list" else "Grocery list · $toBuy ${if (toBuy == 1) "item" else "items"} to buy",
                onClick = onGrocery,
            )
        }
    }
}

@Composable
private fun DayRow(
    date: LocalDate,
    meal: PlannedWithDish?,
    isToday: Boolean,
    onAdd: () -> Unit,
    onOpen: (PlannedWithDish) -> Unit,
) {
    val dayBox: @Composable () -> Unit = {
        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()), fontSize = 12.sp, color = Muted)
            Text("${date.dayOfMonth}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    if (meal == null) {
        RowCard(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).dashedBorder(),
            border = BorderStroke(0.dp, androidx.compose.ui.graphics.Color.Transparent),
            color = androidx.compose.ui.graphics.Color.Transparent,
            onClick = onAdd,
        ) {
            Row(Modifier.padding(horizontal = 14.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                dayBox()
                Text("Add a dish", Modifier.weight(1f).padding(start = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
                Icon(Icons.Default.Add, contentDescription = null, tint = Green)
            }
        }
    } else {
        RowCard(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            border = if (isToday) BorderStroke(2.dp, Green) else BorderStroke(1.dp, Border),
            onClick = { onOpen(meal) },
        ) {
            Row(Modifier.padding(horizontal = 14.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                dayBox()
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(meal.dishName, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (meal.missingCount == 0) "All ingredients at home" else "Missing ${meal.missingCount} ingredient${if (meal.missingCount == 1) "" else "s"}",
                        fontSize = 13.sp,
                        color = Muted,
                    )
                }
                StatusPill(if (meal.missingCount == 0) "Ready" else "To buy", ready = meal.missingCount == 0)
            }
        }
    }
}
