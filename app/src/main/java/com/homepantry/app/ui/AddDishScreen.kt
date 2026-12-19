package com.homepantry.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homepantry.app.data.DishWithCount
import com.homepantry.app.data.Repository
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDishScreen(
    repo: Repository,
    day: Long,
    meal: String,
    onBack: () -> Unit,
    onPick: (dishId: Long) -> Unit,
    onNew: (name: String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val dishes by repo.dishes.collectAsState(emptyList())
    val recent by repo.recentDishes.collectAsState(emptyList())
    val q = query.trim()
    val matches = remember(q, dishes) {
        if (q.isEmpty()) emptyList() else dishes.filter { it.name.contains(q, ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Add a dish", LocalDate.ofEpochDay(day).longLabel().let { "For $it · $meal" }, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("What are you cooking?") },
            )

            if (q.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(if (matches.isEmpty()) "Not in your dish list yet" else "Found in your dish list")
                    matches.forEach { DishPickRow(it) { onPick(it.id) } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(if (matches.isEmpty()) "Add it once, reuse it forever" else "Not what you want?")
                    Surface(
                        onClick = { onNew(q) },
                        modifier = Modifier.fillMaxWidth().dashedBorder(DashBorder),
                        shape = RoundedCornerShape(16.dp),
                        color = androidx.compose.ui.graphics.Color.Transparent,
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Green)
                            Text("Add “$q” as a new dish", Modifier.padding(start = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
                        }
                    }
                }
            } else {
                if (recent.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("Recently cooked")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recent.forEach { FilterPill(it.name, selected = false, onClick = { onPick(it.id) }) }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("All dishes")
                    if (dishes.isEmpty()) {
                        Text("No dishes yet. Type a name above to add your first one.", color = Muted, fontSize = 15.sp)
                    }
                    dishes.forEach { DishPickRow(it) { onPick(it.id) } }
                }
            }
        }
    }
}

@Composable
private fun DishPickRow(dish: DishWithCount, onSelect: () -> Unit) {
    RowCard(Modifier.fillMaxWidth(), onClick = onSelect) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dish.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("${dish.ingredientCount} ingredients · ${dish.meal}", fontSize = 13.sp, color = Muted)
            }
            Surface(shape = RoundedCornerShape(50), color = Green) {
                Text("Select", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}
