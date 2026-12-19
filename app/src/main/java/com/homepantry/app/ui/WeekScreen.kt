package com.homepantry.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homepantry.app.data.MEALS
import com.homepantry.app.data.PlannedWithDish
import com.homepantry.app.data.Repository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale

@Composable
fun WeekScreen(
    repo: Repository,
    onAdd: (day: Long, meal: String) -> Unit,
    onOpen: (day: Long, meal: String, dishId: Long) -> Unit,
    onGrocery: () -> Unit,
) {
    var weekOffset by remember { mutableIntStateOf(0) }
    val start = remember(weekOffset) { weekStart().plusWeeks(weekOffset.toLong()) }
    val today = remember { LocalDate.now() }
    val end = start.plusDays(6)
    val flow = remember(start) { repo.planned(start.toEpochDay(), end.toEpochDay()) }
    val planned by flow.collectAsState(emptyList())
    val toBuy by repo.toBuyCount.collectAsState(0)
    val byDay = planned.groupBy { it.day }.mapValues { (_, meals) -> meals.associateBy { it.meal } }

    val month = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    val title = if (start.month == end.month) {
        "${start.format(month)} ${start.dayOfMonth} – ${end.dayOfMonth}"
    } else {
        "${start.format(month)} ${start.dayOfMonth} – ${end.format(month)} ${end.dayOfMonth}"
    }
    val overline = when (weekOffset) {
        0 -> "THIS WEEK"
        1 -> "NEXT WEEK"
        -1 -> "LAST WEEK"
        else -> "WEEK OF ${start.format(month).uppercase(Locale.getDefault())} ${start.dayOfMonth}"
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = title,
            subtitle = "${planned.size} of ${7 * MEALS.size} meals planned",
            overline = overline,
            action = {
                Row {
                    IconButton(onClick = { weekOffset-- }) { Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous week") }
                    IconButton(onClick = { weekOffset++ }) { Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next week") }
                }
            },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (i in 0..6) {
                val date = start.plusDays(i.toLong())
                DayRow(
                    date = date,
                    meals = byDay[date.toEpochDay()] ?: emptyMap(),
                    isToday = date == today,
                    onAdd = { meal -> onAdd(date.toEpochDay(), meal) },
                    onOpen = { m -> onOpen(date.toEpochDay(), m.meal, m.dishId) },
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

/** One day: date header plus a row per meal slot (planned dish or "add" tap target). */
@Composable
private fun DayRow(
    date: LocalDate,
    meals: Map<String, PlannedWithDish>,
    isToday: Boolean,
    onAdd: (meal: String) -> Unit,
    onOpen: (PlannedWithDish) -> Unit,
) {
    RowCard(
        Modifier.fillMaxWidth(),
        border = if (isToday) BorderStroke(2.dp, Green) else BorderStroke(1.dp, Border),
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()), fontSize = 12.sp, color = Muted)
                    Text("${date.dayOfMonth}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (isToday) StatusPill("Today", ready = true)
            }
            MEALS.forEach { slot ->
                SlotRow(slot = slot, meal = meals[slot], onAdd = onAdd, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun SlotRow(
    slot: String,
    meal: PlannedWithDish?,
    onAdd: (meal: String) -> Unit,
    onOpen: (PlannedWithDish) -> Unit,
) {
    if (meal == null) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable { onAdd(slot) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(slot, Modifier.width(64.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted)
            Text("Add a dish", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Green)
            Icon(Icons.Default.Add, contentDescription = null, tint = Green, modifier = Modifier.size(18.dp))
        }
    } else {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable { onOpen(meal) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(slot, Modifier.width(64.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted)
            Text(
                meal.dishName,
                Modifier.weight(1f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusPill(if (meal.missingCount == 0) "Ready" else "To buy", ready = meal.missingCount == 0)
        }
    }
}
