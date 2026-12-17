package com.homepantry.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.homepantry.app.data.Repository

object Routes {
    const val WEEK = "week"
    const val DISHES = "dishes"
    const val GROCERY = "grocery"
    const val ADD = "add/{day}"
    const val INGREDIENTS = "ingredients/{day}/{dishId}"
    const val NEW = "new?day={day}&name={name}"

    fun add(day: Long) = "add/$day"
    fun ingredients(day: Long, dishId: Long) = "ingredients/$day/$dishId"
    fun newDish(day: Long = -1L, name: String = "") = "new?day=$day&name=${Uri.encode(name)}"
}

private fun NavController.goTab(route: String) {
    navigate(route) {
        popUpTo(Routes.WEEK) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavController.backTo(route: String) {
    navigate(route) {
        popUpTo(Routes.WEEK) { inclusive = false }
        launchSingleTop = true
    }
}

@Composable
fun App(repo: Repository) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple(Routes.WEEK, "Week", Icons.Default.Home),
        Triple(Routes.DISHES, "Dishes", Icons.Default.Menu),
        Triple(Routes.GROCERY, "Groceries", Icons.Default.ShoppingCart),
    )

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            if (tabs.any { it.first == route }) {
                NavigationBar(containerColor = Color.White) {
                    tabs.forEach { (r, label, icon) ->
                        NavigationBarItem(
                            selected = route == r,
                            onClick = { nav.goTab(r) },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.WEEK, modifier = Modifier.padding(padding)) {
            composable(Routes.WEEK) {
                WeekScreen(
                    repo,
                    onAdd = { day -> nav.navigate(Routes.add(day)) },
                    onOpen = { day, dishId -> nav.navigate(Routes.ingredients(day, dishId)) },
                    onGrocery = { nav.goTab(Routes.GROCERY) },
                )
            }
            composable(
                Routes.ADD,
                arguments = listOf(navArgument("day") { type = NavType.LongType }),
            ) { e ->
                val day = e.arguments!!.getLong("day")
                AddDishScreen(
                    repo,
                    day = day,
                    onBack = { nav.popBackStack() },
                    onPick = { dishId -> nav.navigate(Routes.ingredients(day, dishId)) },
                    onNew = { name -> nav.navigate(Routes.newDish(day, name)) },
                )
            }
            composable(
                Routes.INGREDIENTS,
                arguments = listOf(
                    navArgument("day") { type = NavType.LongType },
                    navArgument("dishId") { type = NavType.LongType },
                ),
            ) { e ->
                IngredientsScreen(
                    repo,
                    day = e.arguments!!.getLong("day"),
                    dishId = e.arguments!!.getLong("dishId"),
                    onBack = { nav.popBackStack() },
                    onDone = { hasMissing -> nav.backTo(if (hasMissing) Routes.GROCERY else Routes.WEEK) },
                )
            }
            composable(
                Routes.NEW,
                arguments = listOf(
                    navArgument("day") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { e ->
                val day = e.arguments!!.getLong("day")
                NewDishScreen(
                    repo,
                    initialName = e.arguments!!.getString("name").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onSaved = { dishId ->
                        if (day >= 0) {
                            nav.navigate(Routes.ingredients(day, dishId)) {
                                popUpTo(Routes.NEW) { inclusive = true }
                            }
                        } else {
                            nav.popBackStack()
                        }
                    },
                )
            }
            composable(Routes.DISHES) { DishesScreen(repo, onNew = { nav.navigate(Routes.newDish()) }) }
            composable(Routes.GROCERY) { GroceryScreen(repo) }
        }
    }
}
