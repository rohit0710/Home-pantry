package com.homepantry.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Dish::class, Ingredient::class, PlannedMeal::class, GroceryItem::class,
        GroceryLink::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): PantryDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        /** v2 adds grocery_links, tying grocery items to the day that needed them. */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `grocery_links` (" +
                        "`groceryId` INTEGER NOT NULL, `day` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`groceryId`, `day`), " +
                        "FOREIGN KEY(`groceryId`) REFERENCES `grocery_items`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_links_day` ON `grocery_links` (`day`)")
            }
        }

        /** v3 gives each day meal slots: planned_meals gains a meal column (backfilled from the
         *  dish's own meal tag) and grocery links become per-slot. */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_planned_meals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`day` INTEGER NOT NULL, `dishId` INTEGER NOT NULL, " +
                        "`missingCount` INTEGER NOT NULL, `meal` TEXT NOT NULL, " +
                        "FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `_new_planned_meals` (`id`, `day`, `dishId`, `missingCount`, `meal`) " +
                        "SELECT `id`, `day`, `dishId`, `missingCount`, " +
                        "(SELECT `meal` FROM `dishes` WHERE `dishes`.`id` = `planned_meals`.`dishId`) " +
                        "FROM `planned_meals`"
                )
                db.execSQL("DROP TABLE `planned_meals`")
                db.execSQL("ALTER TABLE `_new_planned_meals` RENAME TO `planned_meals`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_dishId` ON `planned_meals` (`dishId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_day` ON `planned_meals` (`day`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_meals_day_meal` ON `planned_meals` (`day`, `meal`)")

                // v2 links carried no slot; they cannot be mapped to v3 slots, so the table is
                // rebuilt empty. Items they referred to simply stay on the grocery list.
                db.execSQL("DROP TABLE IF EXISTS `grocery_links`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `grocery_links` (" +
                        "`groceryId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `meal` TEXT NOT NULL, " +
                        "PRIMARY KEY(`groceryId`, `day`, `meal`), " +
                        "FOREIGN KEY(`groceryId`) REFERENCES `grocery_items`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_links_day` ON `grocery_links` (`day`)")
            }
        }

        /** v4 introduces profiles: dishes, plans and groceries each gain a profileId, and all
         *  existing data moves under a new default "Home" profile (id 1). */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profiles` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `theme` TEXT NOT NULL )"
                )
                db.execSQL("INSERT INTO profiles (`name`, `theme`) VALUES ('Home', 'garden')")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_dishes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`meal` TEXT NOT NULL, `profileId` INTEGER NOT NULL )"
                )
                db.execSQL("INSERT INTO `_new_dishes` SELECT `id`, `name`, `meal`, 1 FROM `dishes`")
                db.execSQL("DROP TABLE `dishes`")
                db.execSQL("ALTER TABLE `_new_dishes` RENAME TO `dishes`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_planned_meals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`day` INTEGER NOT NULL, `dishId` INTEGER NOT NULL, " +
                        "`missingCount` INTEGER NOT NULL, `meal` TEXT NOT NULL, `profileId` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `_new_planned_meals` " +
                        "SELECT `id`, `day`, `dishId`, `missingCount`, `meal`, 1 FROM `planned_meals`"
                )
                db.execSQL("DROP TABLE `planned_meals`")
                db.execSQL("ALTER TABLE `_new_planned_meals` RENAME TO `planned_meals`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_dishId` ON `planned_meals` (`dishId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_day` ON `planned_meals` (`day`)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_meals_profileId_day_meal` " +
                        "ON `planned_meals` (`profileId`, `day`, `meal`)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_grocery_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`amount` TEXT NOT NULL, `source` TEXT, `aisle` TEXT NOT NULL, " +
                        "`bought` INTEGER NOT NULL, `profileId` INTEGER NOT NULL )"
                )
                db.execSQL(
                    "INSERT INTO `_new_grocery_items` " +
                        "SELECT `id`, `name`, `amount`, `source`, `aisle`, `bought`, 1 FROM `grocery_items`"
                )
                db.execSQL("DROP TABLE `grocery_items`")
                db.execSQL("ALTER TABLE `_new_grocery_items` RENAME TO `grocery_items`")
            }
        }

        /** v5 removes the (short-lived) profiles experiment: dishes, plans and groceries
         *  lose their profileId again. Data created under the default profile is kept;
         *  anything planned in a second profile is dropped. Devices that never installed
         *  the v4 app pass straight through this migration's schema. */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_dishes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`meal` TEXT NOT NULL )"
                )
                db.execSQL("INSERT INTO `_new_dishes` SELECT `id`, `name`, `meal` FROM `dishes` WHERE `profileId` = 1")
                db.execSQL("DROP TABLE `dishes`")
                db.execSQL("ALTER TABLE `_new_dishes` RENAME TO `dishes`")
                db.execSQL("DELETE FROM `ingredients` WHERE `dishId` NOT IN (SELECT `id` FROM `dishes`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_planned_meals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`day` INTEGER NOT NULL, `dishId` INTEGER NOT NULL, " +
                        "`missingCount` INTEGER NOT NULL, `meal` TEXT NOT NULL, " +
                        "FOREIGN KEY(`dishId`) REFERENCES `dishes`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `_new_planned_meals` (`id`, `day`, `dishId`, `missingCount`, `meal`) " +
                        "SELECT `id`, `day`, `dishId`, `missingCount`, `meal` " +
                        "FROM `planned_meals` WHERE `profileId` = 1"
                )
                db.execSQL("DROP TABLE `planned_meals`")
                db.execSQL("ALTER TABLE `_new_planned_meals` RENAME TO `planned_meals`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_dishId` ON `planned_meals` (`dishId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_day` ON `planned_meals` (`day`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_meals_day_meal` ON `planned_meals` (`day`, `meal`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_grocery_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`amount` TEXT NOT NULL, `source` TEXT, `aisle` TEXT NOT NULL, " +
                        "`bought` INTEGER NOT NULL )"
                )
                db.execSQL(
                    "INSERT INTO `_new_grocery_items` " +
                        "SELECT `id`, `name`, `amount`, `source`, `aisle`, `bought` " +
                        "FROM `grocery_items` WHERE `profileId` = 1"
                )
                db.execSQL("DROP TABLE `grocery_items`")
                db.execSQL("ALTER TABLE `_new_grocery_items` RENAME TO `grocery_items`")
                db.execSQL("DELETE FROM `grocery_links` WHERE `groceryId` NOT IN (SELECT `id` FROM `grocery_items`)")

                db.execSQL("DROP TABLE IF EXISTS `profiles`")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "home_pantry.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { instance = it }
            }
    }
}
