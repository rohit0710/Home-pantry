package com.homepantry.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "dishes")
data class Dish(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val meal: String,
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [ForeignKey(Dish::class, ["id"], ["dishId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dishId")],
)
data class Ingredient(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dishId: Long,
    val name: String,
    val amount: String,
)

/** One dish planned for one day (day = LocalDate.toEpochDay()). */
@Entity(
    tableName = "planned_meals",
    foreignKeys = [ForeignKey(Dish::class, ["id"], ["dishId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dishId"), Index("day")],
)
data class PlannedMeal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val dishId: Long,
    val missingCount: Int,
)

@Entity(tableName = "grocery_items")
data class GroceryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: String,
    /** Dish name(s) this item is for; null when the user added it by hand. */
    val source: String?,
    val aisle: String,
    val bought: Boolean = false,
)

data class DishWithCount(val id: Long, val name: String, val meal: String, val ingredientCount: Int)

data class PlannedWithDish(
    val id: Long,
    val day: Long,
    val dishId: Long,
    val missingCount: Int,
    val dishName: String,
)
