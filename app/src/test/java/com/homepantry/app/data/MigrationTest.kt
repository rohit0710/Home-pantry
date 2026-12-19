package com.homepantry.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Upgrades a hand-built v1 database through all migrations and checks the data survives. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    @Test
    fun `v1 database migrates to the current schema keeping dishes plans and groceries`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("home_pantry.db")
        dbFile.parentFile!!.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // The schema exactly as shipped in v0.1.0 (version 1).
        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            raw.execSQL("CREATE TABLE IF NOT EXISTS `dishes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `meal` TEXT NOT NULL)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `ingredients` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dishId` INTEGER NOT NULL, `name` TEXT NOT NULL, `amount` TEXT NOT NULL, FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_ingredients_dishId` ON `ingredients` (`dishId`)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `planned_meals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` INTEGER NOT NULL, `dishId` INTEGER NOT NULL, `missingCount` INTEGER NOT NULL, FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_dishId` ON `planned_meals` (`dishId`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_day` ON `planned_meals` (`day`)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `grocery_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `amount` TEXT NOT NULL, `source` TEXT, `aisle` TEXT NOT NULL, `bought` INTEGER NOT NULL)")

            raw.execSQL("INSERT INTO dishes (name, meal) VALUES ('Dal tadka', 'Lunch')")
            raw.execSQL("INSERT INTO ingredients (dishId, name, amount) VALUES (1, 'Toor dal', '1 cup')")
            raw.execSQL("INSERT INTO planned_meals (day, dishId, missingCount) VALUES (20000, 1, 2)")
            raw.execSQL("INSERT INTO grocery_items (name, amount, source, aisle, bought) VALUES ('Onions', '2', 'Dal tadka', 'Produce', 0)")
            raw.execSQL("PRAGMA user_version = 1")
        } finally {
            raw.close()
        }

        // Opening with the current app database runs the full migration chain and
        // validates the final schema.
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "home_pantry.db")
            .addMigrations(
                AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()

            assertEquals("Dal tadka", dao.dish(1)?.name)
            assertEquals(listOf("Toor dal" to "1 cup"), dao.ingredients(1).map { it.name to it.amount })

            // The old single meal-per-day row is backfilled into its slot from the dish's meal tag.
            val planned = dao.planned(20000, 20000).first()
            assertEquals(listOf("Lunch" to "Dal tadka"), planned.map { it.meal to it.dishName })
            assertEquals(2, planned[0].missingCount)

            // Grocery items survive the link-table rebuild.
            assertEquals(listOf("Onions"), dao.groceries().first().map { it.name })
            assertEquals(1, dao.toBuyCount().first())

            // Planning in the migrated slot works and replaces the migrated row.
            val repo = Repository(db)
            repo.planDish(20000, "Lunch", dao.dish(1)!!, emptyList())
            assertEquals(
                listOf("Lunch" to "Dal tadka"),
                dao.planned(20000, 20000).first().map { it.meal to it.dishName },
            )
            // The hand-carried grocery item (no link) is untouched.
            assertEquals(listOf("Onions"), dao.groceries().first().map { it.name })
        } finally {
            db.close()
        }
    }

    @Test
    fun `a v4 database with profiles migrates back to the shared schema keeping profile 1 data`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("home_pantry.db")
        dbFile.parentFile!!.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // The short-lived v4 schema: everything carried a profileId.
        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            raw.execSQL("CREATE TABLE IF NOT EXISTS `profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `theme` TEXT NOT NULL )")
            raw.execSQL("INSERT INTO profiles (`name`, `theme`) VALUES ('Home', 'garden')") // id 1
            raw.execSQL("INSERT INTO profiles (`name`, `theme`) VALUES ('Other', 'lilac')")  // id 2
            raw.execSQL("CREATE TABLE IF NOT EXISTS `dishes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `meal` TEXT NOT NULL, `profileId` INTEGER NOT NULL )")
            raw.execSQL("INSERT INTO dishes (`id`, `name`, `meal`, `profileId`) VALUES (1, 'Dal tadka', 'Lunch', 1)")
            raw.execSQL("INSERT INTO dishes (`id`, `name`, `meal`, `profileId`) VALUES (2, 'Pasta', 'Dinner', 2)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `ingredients` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dishId` INTEGER NOT NULL, `name` TEXT NOT NULL, `amount` TEXT NOT NULL, FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_ingredients_dishId` ON `ingredients` (`dishId`)")
            raw.execSQL("INSERT INTO ingredients (`id`, `dishId`, `name`, `amount`) VALUES (1, 1, 'Toor dal', '1 cup')")
            raw.execSQL("INSERT INTO ingredients (`id`, `dishId`, `name`, `amount`) VALUES (2, 2, 'Penne', '500 g')")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `planned_meals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` INTEGER NOT NULL, `dishId` INTEGER NOT NULL, `missingCount` INTEGER NOT NULL, `meal` TEXT NOT NULL, `profileId` INTEGER NOT NULL, FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_dishId` ON `planned_meals` (`dishId`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_day` ON `planned_meals` (`day`)")
            raw.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_meals_profileId_day_meal` ON `planned_meals` (`profileId`, `day`, `meal`)")
            raw.execSQL("INSERT INTO planned_meals (`id`, `day`, `dishId`, `missingCount`, `meal`, `profileId`) VALUES (1, 20000, 1, 1, 'Lunch', 1)")
            raw.execSQL("INSERT INTO planned_meals (`id`, `day`, `dishId`, `missingCount`, `meal`, `profileId`) VALUES (2, 20001, 2, 0, 'Dinner', 2)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `grocery_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `amount` TEXT NOT NULL, `source` TEXT, `aisle` TEXT NOT NULL, `bought` INTEGER NOT NULL, `profileId` INTEGER NOT NULL )")
            raw.execSQL("INSERT INTO grocery_items (`id`, `name`, `amount`, `source`, `aisle`, `bought`, `profileId`) VALUES (1, 'Onions', '2', 'Dal tadka', 'Produce', 0, 1)")
            raw.execSQL("INSERT INTO grocery_items (`id`, `name`, `amount`, `source`, `aisle`, `bought`, `profileId`) VALUES (2, 'Penne', '500 g', 'Pasta', 'Pantry', 0, 2)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `grocery_links` (`groceryId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `meal` TEXT NOT NULL, PRIMARY KEY(`groceryId`, `day`, `meal`), FOREIGN KEY(`groceryId`) REFERENCES `grocery_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_links_day` ON `grocery_links` (`day`)")
            raw.execSQL("INSERT INTO grocery_links (`groceryId`, `day`, `meal`) VALUES (1, 20000, 'Lunch')")
            raw.execSQL("PRAGMA user_version = 4")
        } finally {
            raw.close()
        }

        val db = Room.databaseBuilder(context, AppDatabase::class.java, "home_pantry.db")
            .addMigrations(AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()

            // Profile 1's data survives; the second profile's data is gone.
            assertEquals(listOf("Dal tadka"), dao.dishes().first().map { it.name })
            assertEquals(listOf("Lunch" to "Dal tadka"), dao.planned(20000, 20006).first().map { it.meal to it.dishName })
            assertEquals(listOf("Onions"), dao.groceries().first().map { it.name })
            assertEquals(listOf("Toor dal" to "1 cup"), dao.ingredients(1).map { it.name to it.amount })
        } finally {
            db.close()
        }
    }
}
