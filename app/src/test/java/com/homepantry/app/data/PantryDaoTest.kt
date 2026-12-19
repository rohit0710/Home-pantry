package com.homepantry.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** DAO-level query tests against an in-memory Room database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PantryDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: PantryDao

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.dao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun saveDish(name: String, meal: String = "Dinner", items: List<Pair<String, String>> = emptyList()): Dish {
        val id = dao.insertDish(Dish(name = name, meal = meal))
        dao.insertIngredients(items.map { Ingredient(dishId = id, name = it.first, amount = it.second) })
        return dao.dish(id)!!
    }

    @Test
    fun `dishes flow carries per-dish ingredient counts`() = runTest {
        saveDish("Dal tadka", items = listOf("Toor dal" to "1 cup", "Onions" to "2"))
        saveDish("Rajma", items = listOf("Rajma" to "1 cup"))

        val dishes = dao.dishes().first()

        assertEquals(
            listOf("Dal tadka" to 2, "Rajma" to 1),
            dishes.map { it.name to it.ingredientCount },
        )
    }

    @Test
    fun `dishes are listed case-insensitively by name`() = runTest {
        saveDish("banana bread")
        saveDish("Apple pie")
        saveDish("apple crumble")

        val names = dao.dishes().first().map { it.name }

        // COLLATE NOCASE sorts "apple crumble" < "Apple pie" < "banana bread".
        assertEquals(listOf("apple crumble", "Apple pie", "banana bread"), names)
    }

    @Test
    fun `openItem matches case-insensitively but only unbought items`() = runTest {
        dao.insertGrocery(GroceryItem(name = "Milk", amount = "1 L", source = null, aisle = "Dairy"))

        assertEquals("Milk", dao.openItem("milk")?.name)

        dao.setBought(dao.openItem("Milk")!!.id, true)
        assertNull(dao.openItem("Milk"))
        assertNull(dao.openItem("milk"))
    }

    @Test
    fun `planned returns only meals inside the day range`() = runTest {
        val dishA = saveDish("Dish A")
        val dishB = saveDish("Dish B")
        val dishC = saveDish("Dish C")
        dao.insertPlanned(PlannedMeal(day = 100, dishId = dishA.id, missingCount = 0, meal = "Lunch"))
        dao.insertPlanned(PlannedMeal(day = 101, dishId = dishB.id, missingCount = 2, meal = "Dinner"))
        dao.insertPlanned(PlannedMeal(day = 102, dishId = dishC.id, missingCount = 0, meal = "Snack"))

        val midWeek = dao.planned(101, 101).first()

        assertEquals(listOf("Dinner" to "Dish B"), midWeek.map { it.meal to it.dishName })
        assertEquals(listOf(2), midWeek.map { it.missingCount })

        val wholeWeek = dao.planned(100, 106).first()
        assertEquals(3, wholeWeek.size)
    }

    @Test
    fun `clearSlot removes only that day's slot`() = runTest {
        val dishA = saveDish("Dish A")
        val dishB = saveDish("Dish B")
        val dishC = saveDish("Dish C")
        dao.insertPlanned(PlannedMeal(day = 100, dishId = dishA.id, missingCount = 0, meal = "Lunch"))
        dao.insertPlanned(PlannedMeal(day = 100, dishId = dishB.id, missingCount = 0, meal = "Dinner"))
        dao.insertPlanned(PlannedMeal(day = 101, dishId = dishC.id, missingCount = 0, meal = "Lunch"))

        dao.clearSlot(100, "Lunch")

        val remaining = dao.planned(100, 106).first()
        assertEquals(
            listOf(Triple(100L, "Dinner", "Dish B"), Triple(101L, "Lunch", "Dish C")),
            remaining.map { Triple(it.day, it.meal, it.dishName) },
        )
    }

    @Test
    fun `recentDishes returns the four most recently planned dishes`() = runTest {
        val names = listOf("One", "Two", "Three", "Four", "Five", "Six")
        val dishes = names.map { saveDish(it) }
        // Plan them oldest-first: Six is planned last, so it must come first in recents.
        dishes.take(5).forEachIndexed { index, dish ->
            dao.insertPlanned(PlannedMeal(day = 100L + index, dishId = dish.id, missingCount = 0, meal = "Dinner"))
        }

        val recents = dao.recentDishes().first()

        assertEquals(listOf("Five", "Four", "Three", "Two"), recents.map { it.name })
    }

    @Test
    fun `groceries are listed by name and toBuyCount ignores bought items`() = runTest {
        dao.insertGrocery(GroceryItem(name = "Onions", amount = "2", source = null, aisle = "Produce"))
        dao.insertGrocery(GroceryItem(name = "Milk", amount = "1 L", source = null, aisle = "Dairy"))

        assertEquals(2, dao.toBuyCount().first())

        val milk = dao.openItem("Milk")!!
        dao.setBought(milk.id, true)

        assertEquals(1, dao.toBuyCount().first())
        // Sorted by name (NOCASE), bought items stay in the list until cleared.
        assertEquals(listOf("Milk", "Onions"), dao.groceries().first().map { it.name })
    }

    @Test
    fun `deleting a dish cascades to its ingredients and planned meals`() = runTest {
        val dish = saveDish("Curry", items = listOf("Onions" to "2", "Chicken" to "500 g"))
        dao.insertPlanned(PlannedMeal(day = 100, dishId = dish.id, missingCount = 2, meal = "Dinner"))

        dao.deleteDish(dish.id)

        assertEquals(0, dao.dishCount())
        assertEquals(0, dao.planned(100, 106).first().size)
    }
}
