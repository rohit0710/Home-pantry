package com.homepantry.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homepantry.app.data.MEALS
import com.homepantry.app.data.Repository
import kotlinx.coroutines.launch

private class IngRow(name: String = "", amount: String = "") {
    var name by mutableStateOf(name)
    var amount by mutableStateOf(amount)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewDishScreen(
    repo: Repository,
    initialName: String,
    defaultMeal: String = "Dinner",
    onBack: () -> Unit,
    onSaved: (dishId: Long) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var meal by remember { mutableStateOf(defaultMeal) }
    val rows = remember { mutableStateListOf(IngRow()) }
    val scope = rememberCoroutineScope()
    val canSave = name.isNotBlank() && rows.any { it.name.isNotBlank() }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("New dish", "Not in your list yet · we’ll save it for next time", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Dish name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Meal")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MEALS.forEach { FilterPill(it, selected = it == meal, onClick = { meal = it }) }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Ingredients")
                rows.forEachIndexed { index, row ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = row.name,
                            onValueChange = { row.name = it },
                            placeholder = { Text("Ingredient") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.5f),
                        )
                        OutlinedTextField(
                            value = row.amount,
                            onValueChange = { row.amount = it },
                            placeholder = { Text("Amount") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        if (rows.size > 1) {
                            IconButton(onClick = { rows.removeAt(index) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove ingredient")
                            }
                        }
                    }
                }
                Surface(
                    onClick = { rows.add(IngRow()) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).dashedBorder(DashBorder, radius = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent,
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Green)
                        Text("Add ingredient", Modifier.padding(start = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
                    }
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)) {
            PrimaryButton(
                text = "Save dish & check ingredients",
                enabled = canSave,
                onClick = {
                    scope.launch {
                        val id = repo.saveDish(name, meal, rows.map { it.name to it.amount })
                        onSaved(id)
                    }
                },
            )
        }
    }
}
