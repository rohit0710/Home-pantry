package com.homepantry.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homepantry.app.data.Dish
import com.homepantry.app.data.Ingredient
import com.homepantry.app.data.Repository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale

@Composable
fun IngredientsScreen(
    repo: Repository,
    day: Long,
    meal: String,
    dishId: Long,
    onBack: () -> Unit,
    onDone: (hasMissing: Boolean) -> Unit,
    onChangeDish: () -> Unit = {},
) {
    var dish by remember { mutableStateOf<Dish?>(null) }
    var items by remember { mutableStateOf<List<Ingredient>>(emptyList()) }
    var isPlanned by remember { mutableStateOf(false) }
    // true = at home. Everything starts at home; tap to flag what you need to buy.
    val atHome = remember { mutableStateMapOf<Long, Boolean>() }
    val scope = rememberCoroutineScope()
    val date = LocalDate.ofEpochDay(day)

    LaunchedEffect(dishId) {
        dish = repo.dish(dishId)
        items = repo.ingredients(dishId)
        items.forEach { atHome[it.id] = true }
        isPlanned = repo.planned(day, day).first().any { it.dishId == dishId && it.meal == meal }
    }

    val missing = items.filter { atHome[it.id] == false }
    val dayShort = date.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()).lowercase(Locale.getDefault())
    val slot = meal.lowercase(Locale.getDefault())

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(dish?.name ?: "", "${date.longLabel()} · $meal", onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Do you have these at home?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Tap an item to switch it between at home and to buy.", fontSize = 14.sp, color = Muted)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("${items.size - missing.size} at home", ready = true)
                StatusPill("${missing.size} to buy", ready = false)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { ing ->
                val home = atHome[ing.id] != false
                RowCard(
                    Modifier.fillMaxWidth(),
                    color = if (home) androidx.compose.ui.graphics.Color.White else AmberRow,
                ) {
                    Row(Modifier.padding(start = 4.dp, end = 14.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircleCheck(
                            checked = home,
                            onChange = { atHome[ing.id] = it },
                            label = if (home) "${ing.name} is at home" else "${ing.name} needs buying",
                            ring = AmberRing,
                        )
                        Text(ing.name, Modifier.weight(1f).padding(start = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(ing.amount, fontSize = 14.sp, color = Muted)
                    }
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = when {
                    isPlanned && missing.isEmpty() -> "I have everything · update $dayShort $slot"
                    isPlanned -> "Update grocery list · ${missing.size} to buy"
                    missing.isEmpty() -> "I have everything · add to $dayShort $slot"
                    else -> "Add ${missing.size} missing to grocery list"
                },
                enabled = dish != null,
                onClick = {
                    val d = dish ?: return@PrimaryButton
                    scope.launch {
                        repo.planDish(day, meal, d, missing)
                        onDone(missing.isNotEmpty())
                    }
                },
            )
            if (missing.isNotEmpty()) {
                OutlineButton("I have everything instead", onClick = { items.forEach { atHome[it.id] = true } })
            }
            if (isPlanned) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlineButton("Change dish", onChangeDish, Modifier.weight(1f))
                    OutlineButton("Remove from $dayShort $slot", onClick = {
                        scope.launch {
                            repo.unplan(day, meal)
                            onDone(false)
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
