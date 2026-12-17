package com.homepantry.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homepantry.app.data.AISLES
import com.homepantry.app.data.GroceryItem
import com.homepantry.app.data.Repository
import kotlinx.coroutines.launch

@Composable
fun GroceryScreen(repo: Repository) {
    val all by repo.groceries.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    val bought = all.count { it.bought }

    fun addDraft() {
        val text = draft
        if (text.isBlank()) return
        draft = ""
        scope.launch { repo.addGrocery(text) }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(
            title = "Groceries",
            subtitle = if (all.isEmpty()) "Nothing to buy yet" else "$bought of ${all.size} bought",
            action = {
                if (bought > 0) TextButton(onClick = { scope.launch { repo.clearBought() } }) { Text("Clear bought") }
            },
        )
        if (all.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { bought.toFloat() / all.size },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                color = Green,
                trackColor = Border,
            )
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (all.isEmpty()) {
                item {
                    Text(
                        "Plan a dish and mark what you’re missing, and it lands here. You can also add items below.",
                        Modifier.padding(top = 16.dp),
                        color = Muted,
                        fontSize = 15.sp,
                    )
                }
            }
            AISLES.forEach { aisle ->
                val inAisle = all.filter { it.aisle == aisle }
                if (inAisle.isNotEmpty()) {
                    item(key = "h-$aisle") { SectionLabel(aisle, Modifier.padding(top = 10.dp, bottom = 2.dp)) }
                    items(inAisle, key = { it.id }) { item ->
                        GroceryRow(item) { checked -> scope.launch { repo.setBought(item.id, checked) } }
                    }
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Add an extra item…") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addDraft() }),
            )
            FilledIconButton(onClick = { addDraft() }, modifier = Modifier.padding(0.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Add item")
            }
        }
    }
}

@Composable
private fun GroceryRow(item: GroceryItem, onToggle: (Boolean) -> Unit) {
    RowCard(Modifier.fillMaxWidth().alpha(if (item.bought) 0.7f else 1f)) {
        Row(Modifier.padding(start = 4.dp, end = 14.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleCheck(item.bought, onToggle, label = "${item.name} bought")
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    buildString { append(item.name); if (item.amount.isNotBlank()) append(" · ${item.amount}") },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (item.bought) TextDecoration.LineThrough else null,
                )
                Text(item.source?.let { "For $it" } ?: "Added by you", fontSize = 12.sp, color = Muted)
            }
        }
    }
}
