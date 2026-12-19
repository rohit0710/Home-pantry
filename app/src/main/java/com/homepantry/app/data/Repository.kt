package com.homepantry.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

val AISLES = listOf("Dairy", "Produce", "Pantry")
/** Meal slots each day offers, and the values a dish can be tagged with. */
val MEALS = listOf("Breakfast", "Lunch", "Dinner", "Snack")

private val dairy = listOf("milk", "butter", "cream", "paneer", "curd", "yogurt", "yoghurt", "cheese", "ghee")
private val produce = listOf(
    "onion", "tomato", "ginger", "garlic", "coriander", "mint", "chilli", "chili", "lemon",
    "potato", "carrot", "pea", "spinach", "curry leaves", "cauliflower", "capsicum", "bean", "cucumber",
)

fun aisleFor(name: String): String {
    val n = name.lowercase()
    return when {
        dairy.any { n.contains(it) } -> "Dairy"
        produce.any { n.contains(it) } -> "Produce"
        else -> "Pantry"
    }
}

class Repository(private val db: AppDatabase) {
    private val dao = db.dao()

    val dishes: Flow<List<DishWithCount>> = dao.dishes()
    val recentDishes: Flow<List<Dish>> = dao.recentDishes()
    val groceries: Flow<List<GroceryItem>> = dao.groceries()
    val toBuyCount: Flow<Int> = dao.toBuyCount()

    fun planned(fromDay: Long, toDay: Long): Flow<List<PlannedWithDish>> = dao.planned(fromDay, toDay)

    suspend fun dish(id: Long): Dish? = dao.dish(id)
    suspend fun ingredients(dishId: Long): List<Ingredient> = dao.ingredients(dishId)
    suspend fun deleteDish(id: Long) = dao.deleteDish(id)

    /** Saves a dish and its ingredients (name to amount) and returns the new dish id. */
    suspend fun saveDish(name: String, meal: String, items: List<Pair<String, String>>): Long =
        db.withTransaction {
            val id = dao.insertDish(Dish(name = name.trim(), meal = meal))
            dao.insertIngredients(
                items.filter { it.first.isNotBlank() }
                    .map { Ingredient(dishId = id, name = it.first.trim(), amount = it.second.trim()) }
            )
            id
        }

    /** Plans [dish] in [meal] on [day] (replacing any dish already in that slot) and puts
     *  [missing] on the grocery list, dropping items the previous plan added that are no
     *  longer needed. Returns how many items the plan leaves to buy. */
    suspend fun planDish(day: Long, meal: String, dish: Dish, missing: List<Ingredient>): Int =
        db.withTransaction {
            dao.clearSlot(day, meal)
            dao.insertPlanned(PlannedMeal(day = day, dishId = dish.id, missingCount = missing.size, meal = meal))
            unlink(day, meal)
            missing.forEach { addGrocery(it.name, it.amount, dish.name, day, meal) }
            missing.size
        }

    /** Removes the planned [meal] on [day] and any grocery items only it still needed.
     *  Returns how many grocery items were removed. */
    suspend fun unplan(day: Long, meal: String): Int =
        db.withTransaction {
            dao.clearSlot(day, meal)
            unlink(day, meal)
        }

    /** Drops the slot's grocery links; deletes unbought plan-added items that no other slot
     *  needs. Items the user added by hand (source == null) and already-bought items are kept.
     *  Returns how many grocery items were removed. */
    private suspend fun unlink(day: Long, meal: String): Int {
        val ids = dao.linksFor(day, meal).map { it.groceryId }.distinct()
        dao.deleteLinks(day, meal)
        var removed = 0
        ids.forEach { id ->
            if (dao.linkCount(id) == 0) {
                val item = dao.grocery(id)
                if (item != null && !item.bought && item.source != null) {
                    dao.deleteGrocery(id)
                    removed++
                }
            }
        }
        return removed
    }

    suspend fun addGrocery(
        name: String,
        amount: String = "",
        source: String? = null,
        day: Long? = null,
        meal: String = "",
    ) {
        val n = name.trim()
        if (n.isEmpty()) return
        val existing = dao.openItem(n)
        if (existing != null) {
            if (day != null) dao.insertLink(GroceryLink(groceryId = existing.id, day = day, meal = meal))
            // Only merge sources onto plan-added items: hand-added items stay hand-added
            // (source == null) so reconciliation never deletes them.
            if (source != null && existing.source != null && existing.source.contains(source) != true) {
                dao.updateSource(existing.id, listOfNotNull(existing.source, source).joinToString(", "))
            }
            return
        }
        val id = dao.insertGrocery(GroceryItem(name = n, amount = amount, source = source, aisle = aisleFor(n)))
        if (day != null) dao.insertLink(GroceryLink(groceryId = id, day = day, meal = meal))
    }

    suspend fun setBought(id: Long, bought: Boolean) = dao.setBought(id, bought)
    suspend fun clearBought() = dao.clearBought()

    /** Sample dishes so the app is usable on first launch. Delete them from the Dishes tab. */
    suspend fun seedIfEmpty() {
        if (dao.dishCount() > 0) return
        val samples = listOf(
            Triple("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup", "Onions" to "2", "Tomatoes" to "2", "Garlic" to "4 cloves", "Cumin seeds" to "1 tsp", "Turmeric" to "1/2 tsp", "Ghee" to "1 tbsp")),
            Triple("Chicken curry", "Dinner", listOf("Chicken" to "500 g", "Onions" to "3", "Tomatoes" to "3", "Ginger" to "1 piece", "Garlic" to "6 cloves", "Curd" to "1/2 cup", "Coriander" to "1 bunch", "Garam masala" to "1 tsp", "Chilli powder" to "1 tsp")),
            Triple("Veg pulao", "Lunch", listOf("Basmati rice" to "1 cup", "Carrots" to "1", "Peas" to "1/2 cup", "Onions" to "1", "Whole spices" to "1 tbsp", "Ghee" to "1 tbsp")),
            Triple("Paneer butter masala", "Dinner", listOf("Paneer" to "200 g", "Tomatoes" to "4", "Onions" to "2", "Butter" to "50 g", "Fresh cream" to "100 ml", "Cashews" to "20 g", "Garam masala" to "1 tsp", "Kasuri methi" to "1 tsp")),
            Triple("Paneer tikka", "Dinner", listOf("Paneer" to "250 g", "Curd" to "1/2 cup", "Capsicum" to "1", "Onions" to "1", "Lemon" to "1", "Tikka masala" to "2 tbsp", "Oil" to "1 tbsp")),
            Triple("Rajma", "Lunch", listOf("Rajma" to "1 cup", "Onions" to "2", "Tomatoes" to "3", "Ginger" to "1 piece", "Garlic" to "5 cloves", "Rajma masala" to "2 tsp", "Oil" to "2 tbsp", "Coriander" to "1 bunch")),
        )
        samples.forEach { (name, meal, items) -> saveDish(name, meal, items) }
    }
}
