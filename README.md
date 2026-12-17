# Home Pantry

Android app (Kotlin, Jetpack Compose, Room) for planning the week's dinners and building the grocery list.

## How it works
1. **Week** tab: pick a day and tap "Add a dish".
2. Type the dish name. The app searches your dish list first.
3. Dish found: tick what you have at home; the missing ingredients go to the grocery list.
4. Dish not found: save it once as a new dish (name, meal, ingredients), then run the same check.
5. **Groceries** tab: items grouped by aisle, tick off as you shop, add extras by hand.
6. **Dishes** tab: browse, filter and delete saved dishes.

Six sample dishes are added on first launch; delete them from the Dishes tab.

## Build
Open this folder in Android Studio (Koala or newer) and let it sync, then run on a device or emulator (Android 8.0+).
From the command line: `./gradlew assembleDebug` (needs JDK 17 and an Android SDK; point `local.properties` at it with `sdk.dir=...`).

## Test
`./gradlew test` runs the JVM unit tests: aisle guessing and date helpers (plain JUnit), plus DAO and Repository behavior (Robolectric + in-memory Room).

## Layout
- `data/` Room entities, DAO, repository (aisle guessing, seed data)
- `ui/` theme, shared components, navigation and the six screens
