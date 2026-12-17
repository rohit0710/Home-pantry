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

/** Behavior tests for the Repository: saving dishes, planning weeks and the grocery list. */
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
    fun `planDish records the meal and sends missing items to the grocery list`() = runTest {
        val id = repo.saveDish("Chicken curry", "Dinner", listOf("Chicken" to "500 g", "Onions" to "3"))
        val dish = repo.dish(id)!!
        val missing = listOf(Ingredient(dishId = id, name = "Chicken", amount = "500 g"))

        repo.planDish(day = 100, dish = dish, missing = missing)

        val planned = repo.planned(100, 106).first()
        assertEquals(1, planned.size)
        assertEquals("Chicken curry", planned[0].dishName)
        assertEquals(1, planned[0].missingCount)

        val groceries = repo.groceries.first()
        assertEquals(1, groceries.size)
        assertEquals("Chicken", groceries[0].name)
        assertEquals("500 g", groceries[0].amount)
        assertEquals("Chicken curry", groceries[0].source)
        assertEquals("Pantry", groceries[0].aisle)
    }

    @Test
    fun `planning a second dish on the same day replaces the first`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Toor dal" to "1 cup"))
        val idB = repo.saveDish("Rajma", "Lunch", listOf("Rajma" to "1 cup"))

        repo.planDish(day = 100, dish = repo.dish(idA)!!, missing = emptyList())
        repo.planDish(day = 100, dish = repo.dish(idB)!!, missing = emptyList())

        val planned = repo.planned(100, 106).first()
        assertEquals(listOf("Rajma"), planned.map { it.dishName })
    }

    @Test
    fun `planning the same missing ingredient for two dishes keeps one open item and merges sources`() = runTest {
        val idA = repo.saveDish("Dal tadka", "Lunch", listOf("Onions" to "2"))
        val idB = repo.saveDish("Rajma", "Lunch", listOf("Onions" to "3"))

        repo.planDish(day = 100, dish = repo.dish(idA)!!,
            missing = listOf(Ingredient(dishId = idA, name = "Onions", amount = "2")))
        repo.planDish(day = 101, dish = repo.dish(idB)!!,
            missing = listOf(Ingredient(dishId = idB, name = "Onions", amount = "3")))

        val groceries = repo.groceries.first()
        assertEquals(1, groceries.size)
        assertEquals("Onions", groceries[0].name)
        assertEquals("Dal tadka, Rajma", groceries[0].source)
        // The first plan's amount wins; the item is not duplicated.
        assertEquals("2", groceries[0].amount)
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
}
