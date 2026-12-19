package com.homepantry.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Behavior tests for the Repository: saving dishes, planning meal slots and the grocery list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = Repository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `AppDatabase get returns the same singleton instance`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        org.junit.Assert.assertSame(AppDatabase.get(context), AppDatabase.get(context))
    }

    @Test
    fun `saveDish trims names and drops blank ingredient rows`() = runTest {
        val id = repo.saveDish(
            "  Dal tadka ",
            "Lunch",
            listOf(
                " Toor dal " to " 1 cup ",
                "" to "no name, should be dropped",
                "   " to "blank name, should be dropped",
                "Onions" to "2",
            ),
        )

        val dish = repo.dish(id)
        assertEquals("Dal tadka", dish?.name)
        assertEquals("Lunch", dish?.meal)

        val ingredients = repo.ingredients(id)
        assertEquals(listOf("Toor dal" to "1 cup", "Onions" to "2"),
            ingredients.map { it.name to it.amount })
    }

    @Test
    fun `planDish records the meal slot and sends missing items to the grocery list`() = runTest {
        val id = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g", "Onions" to "3"))
        val dish = repo.dish(id)!!
        val missing = listOf(Ingredient(dishId = id, name = "Chicken", amount = "500 g"))

        repo.planDish(day = 100, meal = "Dinner", dish = dish, missing = missing)

        val planned = repo.planned(100, 106).first()
        assertEquals(1, planned.size)
        assertEquals("Chicken curry", planned[0].dishName)
        assertEquals("Dinner", planned[0].meal)
        assertEquals(1, planned[0].missingCount)

        val groceries = repo.groceries.first()
        assertEquals(1, groceries.size)
        assertEquals("Chicken", groceries[0].name)
        assertEquals("500 g", groceries[0].amount)
        assertEquals("Chicken curry", groceries[0].source)
        assertEquals("Pantry", groceries[0].aisle)
    }

    @Test
    fun `lunch and dinner can be planned on the same day`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup"))
        val idB = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g"))

        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!, missing = emptyList())
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Chicken", amount = "500 g")))

        val planned = repo.planned(100, 100).first()
        assertEquals(mapOf("Lunch" to "Dal tadka", "Dinner" to "Chicken curry"),
            planned.associate { it.meal to it.dishName })
        assertEquals(listOf("Chicken"), repo.groceries.first().map { it.name })
    }

    @Test
    fun `planning a second dish in the same slot replaces the first`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup"))
        val idB = repo.saveDish("Rajma", "Lunch", listOf("Rajma" to "1 cup"))

        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!, missing = emptyList())
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idB)!!, missing = emptyList())

        val planned = repo.planned(100, 106).first()
        assertEquals(listOf("Lunch" to "Rajma"), planned.map { it.meal to it.dishName })
    }

    @Test
    fun `planning the same missing ingredient for two slots keeps one open item and merges sources`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Onions" to "2"))
        val idB = repo.saveDish("Rajma", "Dinner", listOf("Onions" to "3"))

        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Onions", amount = "2")))
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Onions", amount = "3")))

        val groceries = repo.groceries.first()
        assertEquals(1, groceries.size)
        assertEquals("Onions", groceries[0].name)
        assertEquals("Dal tadka, Rajma", groceries[0].source)
        // The first plan's amount wins; the item is not duplicated.
        assertEquals("2", groceries[0].amount)
    }

    @Test
    fun `re-planning a slot with everything at home removes its grocery items`() = runTest {
        val id = repo.saveDish("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup", "Onions" to "2"))
        val dish = repo.dish(id)!!
        val missing = listOf(Ingredient(dishId = id, name = "Toor dal", amount = "1 cup"))
        repo.planDish(day = 100, meal = "Lunch", dish = dish, missing = missing)
        assertEquals(1, repo.groceries.first().size)

        // Second pass: everything is at home now.
        repo.planDish(day = 100, meal = "Lunch", dish = dish, missing = emptyList())

        assertTrue(repo.groceries.first().isEmpty())
    }

    @Test
    fun `re-planning dinner leaves lunch's grocery items alone`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Onions" to "2"))
        val idB = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g"))
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Onions", amount = "2")))
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Chicken", amount = "500 g")))

        // Dinner is re-planned with the chicken already at home; lunch is untouched.
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!, missing = emptyList())

        assertEquals(listOf("Onions"), repo.groceries.first().map { it.name })
        assertEquals(mapOf("Lunch" to "Dal tadka", "Dinner" to "Chicken curry"),
            repo.planned(100, 100).first().associate { it.meal to it.dishName })
    }

    @Test
    fun `an item still needed by another slot survives re-planning the first`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Onions" to "2"))
        val idB = repo.saveDish("Rajma", "Dinner", listOf("Onions" to "3"))
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Onions", amount = "2")))
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Onions", amount = "3")))

        // Lunch no longer needs onions; dinner still does.
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!, missing = emptyList())

        val groceries = repo.groceries.first()
        assertEquals(listOf("Onions"), groceries.map { it.name })
    }

    @Test
    fun `changing the dish in a slot swaps the grocery items`() = runTest {
        val idA = repo.saveDish("Veg pulao", "Lunch", listOf("Basmati rice" to "1 cup"))
        val idB = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g"))
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Basmati rice", amount = "1 cup")))

        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Chicken", amount = "500 g")))

        val groceries = repo.groceries.first()
        assertEquals(listOf("Chicken"), groceries.map { it.name })
        assertEquals("Chicken curry", groceries[0].source)
        assertEquals("Chicken curry", repo.planned(100, 100).first().single().dishName)
    }

    @Test
    fun `bought items stay on the list when their slot is re-planned`() = runTest {
        val id = repo.saveDish("Pasta", "Dinner", listOf("Penne" to "500 g"))
        val dish = repo.dish(id)!!
        repo.planDish(day = 100, meal = "Dinner", dish = dish,
            missing = listOf(Ingredient(dishId = id, name = "Penne", amount = "500 g")))
        val penne = repo.groceries.first().single()
        repo.setBought(penne.id, true)

        repo.planDish(day = 100, meal = "Dinner", dish = dish, missing = emptyList())

        // Already bought on the shopping trip: kept until "Clear bought", not deleted.
        val groceries = repo.groceries.first()
        assertEquals(listOf("Penne"), groceries.map { it.name })
        assertTrue(groceries[0].bought)

        repo.clearBought()
        assertTrue(repo.groceries.first().isEmpty())
    }

    @Test
    fun `unplan removes the meal and its now-unneeded items`() = runTest {
        val id = repo.saveDish("Rajma", "Lunch", listOf("Rajma" to "1 cup"))
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(id)!!,
            missing = listOf(Ingredient(dishId = id, name = "Rajma", amount = "1 cup")))

        repo.unplan(100, "Lunch")

        assertTrue(repo.planned(100, 106).first().isEmpty())
        assertTrue(repo.groceries.first().isEmpty())
    }

    @Test
    fun `unplanning one slot keeps the other slot's items`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Onions" to "2"))
        val idB = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g"))
        repo.planDish(day = 100, meal = "Lunch", dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Onions", amount = "2")))
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Chicken", amount = "500 g")))

        repo.unplan(100, "Dinner")

        assertEquals(listOf("Onions"), repo.groceries.first().map { it.name })
        assertEquals(listOf("Lunch" to "Dal tadka"), repo.planned(100, 100).first().map { it.meal to it.dishName })
    }

    @Test
    fun `addGrocery ignores blank names`() = runTest {
        repo.addGrocery("   ")
        repo.addGrocery("")

        assertEquals(0, repo.groceries.first().size)
        assertEquals(0, repo.toBuyCount.first())
    }

    @Test
    fun `addGrocery assigns an aisle from the item name`() = runTest {
        repo.addGrocery("Paneer", "200 g")
        repo.addGrocery("Basmati rice", "1 kg")

        val groceries = repo.groceries.first()
        assertEquals("Dairy", groceries.first { it.name == "Paneer" }.aisle)
        assertEquals("Pantry", groceries.first { it.name == "Basmati rice" }.aisle)
    }

    @Test
    fun `re-adding a bought item creates a fresh open item`() = runTest {
        repo.addGrocery("Milk", "1 L")
        val bought = repo.groceries.first().single()
        repo.setBought(bought.id, true)

        repo.addGrocery("Milk", "2 L")

        val milks = repo.groceries.first().filter { it.name == "Milk" }
        assertEquals(2, milks.size)
        assertEquals(1, milks.count { it.bought })
        assertEquals(1, repo.toBuyCount.first())
    }

    @Test
    fun `setBought and clearBought manage the shopping state`() = runTest {
        repo.addGrocery("Milk", "1 L")
        repo.addGrocery("Onions", "2")

        val milk = repo.groceries.first().first { it.name == "Milk" }
        repo.setBought(milk.id, true)

        assertEquals(1, repo.toBuyCount.first())

        repo.clearBought()

        val remaining = repo.groceries.first()
        assertEquals(listOf("Onions"), remaining.map { it.name })
    }

    @Test
    fun `deleteDish removes the dish and its ingredients`() = runTest {
        val id = repo.saveDish("Veg pulao", "Lunch", listOf("Basmati rice" to "1 cup", "Peas" to "1/2 cup"))

        repo.deleteDish(id)

        assertNull(repo.dish(id))
        assertTrue(repo.ingredients(id).isEmpty())
        assertTrue(repo.dishes.first().isEmpty())
    }

    @Test
    fun `planDish and unplan report what they changed`() = runTest {
        val id = repo.saveDish("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup"))
        val added = repo.planDish(100, "Lunch", repo.dish(id)!!,
            listOf(Ingredient(dishId = id, name = "Toor dal", amount = "1 cup")))
        assertEquals(1, added)
        assertEquals(1, repo.groceries.first().size)

        assertEquals(1, repo.unplan(100, "Lunch"))
        assertTrue(repo.groceries.first().isEmpty())
    }

    @Test
    fun `recentDishes tracks the last planned dish and constants stay stable`() = runTest {
        assertEquals(listOf("Dairy", "Produce", "Pantry"), AISLES)
        assertTrue(MEALS.containsAll(listOf("Breakfast", "Lunch", "Dinner", "Snack")))

        val id = repo.saveDish("Pasta", "Dinner", listOf("Penne" to "500 g"))
        repo.planDish(100, "Dinner", repo.dish(id)!!, missing = emptyList())

        assertEquals(listOf("Pasta"), repo.recentDishes.first().map { it.name })
    }

    @Test
    fun `seedIfEmpty seeds six sample dishes once`() = runTest {
        repo.seedIfEmpty()
        assertEquals(6, repo.dishes.first().size)

        repo.seedIfEmpty()
        assertEquals(6, repo.dishes.first().size)
    }

    @Test
    fun `seedIfEmpty does not seed when dishes already exist`() = runTest {
        repo.saveDish("My own dish", "Dinner", listOf("Eggs" to "2"))

        repo.seedIfEmpty()

        val dishes = repo.dishes.first()
        assertEquals(listOf("My own dish"), dishes.map { it.name })
    }

    @Test
    fun `hand-added items are never removed by re-planning`() = runTest {
        repo.addGrocery("Milk", "1 L") // by hand, no slot
        val id = repo.saveDish("Pasta", "Dinner", listOf("Milk" to "250 ml"))
        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(id)!!,
            missing = listOf(Ingredient(dishId = id, name = "Milk", amount = "250 ml")))

        // The plan linked to the hand-added item (still one item, still "Added by you").
        val afterPlan = repo.groceries.first()
        assertEquals(listOf("Milk"), afterPlan.map { it.name })
        assertEquals(null, afterPlan[0].source)

        repo.planDish(day = 100, meal = "Dinner", dish = repo.dish(id)!!, missing = emptyList())
        repo.unplan(100, "Dinner")

        assertEquals(listOf("Milk"), repo.groceries.first().map { it.name })
    }
}
