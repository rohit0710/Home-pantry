package com.homepantry.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PantryDao {
    @Query(
        "SELECT d.id, d.name, d.meal, " +
            "(SELECT COUNT(*) FROM ingredients i WHERE i.dishId = d.id) AS ingredientCount " +
            "FROM dishes d ORDER BY d.name COLLATE NOCASE"
    )
    fun dishes(): Flow<List<DishWithCount>>

    @Query("SELECT * FROM dishes WHERE id = :id")
    suspend fun dish(id: Long): Dish?

    @Query("SELECT * FROM ingredients WHERE dishId = :dishId ORDER BY id")
    suspend fun ingredients(dishId: Long): List<Ingredient>

    @Query("SELECT COUNT(*) FROM dishes")
    suspend fun dishCount(): Int

    @Insert
    suspend fun insertDish(dish: Dish): Long

    @Insert
    suspend fun insertIngredients(items: List<Ingredient>)

    @Query("DELETE FROM dishes WHERE id = :id")
    suspend fun deleteDish(id: Long)

    @Query(
        "SELECT p.id, p.day, p.dishId, p.missingCount, p.meal, d.name AS dishName " +
            "FROM planned_meals p JOIN dishes d ON d.id = p.dishId " +
            "WHERE p.day BETWEEN :from AND :to"
    )
    fun planned(from: Long, to: Long): Flow<List<PlannedWithDish>>

    @Query("DELETE FROM planned_meals WHERE day = :day AND meal = :meal")
    suspend fun clearSlot(day: Long, meal: String)

    @Insert
    suspend fun insertPlanned(meal: PlannedMeal)

    @Query(
        "SELECT d.* FROM dishes d JOIN planned_meals p ON p.dishId = d.id " +
            "GROUP BY d.id ORDER BY MAX(p.id) DESC LIMIT 4"
    )
    fun recentDishes(): Flow<List<Dish>>

    @Query("SELECT * FROM grocery_items ORDER BY name COLLATE NOCASE")
    fun groceries(): Flow<List<GroceryItem>>

    @Query("SELECT COUNT(*) FROM grocery_items WHERE bought = 0")
    fun toBuyCount(): Flow<Int>

    @Query("SELECT * FROM grocery_items WHERE bought = 0 AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun openItem(name: String): GroceryItem?

    @Query("SELECT * FROM grocery_items WHERE id = :id")
    suspend fun grocery(id: Long): GroceryItem?

    @Insert
    suspend fun insertGrocery(item: GroceryItem): Long

    @Query("UPDATE grocery_items SET source = :source WHERE id = :id")
    suspend fun updateSource(id: Long, source: String)

    @Query("UPDATE grocery_items SET bought = :bought WHERE id = :id")
    suspend fun setBought(id: Long, bought: Boolean)

    @Query("DELETE FROM grocery_items WHERE bought = 1")
    suspend fun clearBought()

    @Query("SELECT * FROM grocery_links WHERE day = :day AND meal = :meal")
    suspend fun linksFor(day: Long, meal: String): List<GroceryLink>

    @Query("DELETE FROM grocery_links WHERE day = :day AND meal = :meal")
    suspend fun deleteLinks(day: Long, meal: String)

    @Query("SELECT COUNT(*) FROM grocery_links WHERE groceryId = :groceryId")
    suspend fun linkCount(groceryId: Long): Int

    @Query("DELETE FROM grocery_items WHERE id = :id")
    suspend fun deleteGrocery(id: Long)

    @Insert
    suspend fun insertLink(link: GroceryLink)
}
