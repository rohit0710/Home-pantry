# Home Pantry

Android app (Kotlin, Jetpack Compose, Room) for planning the week's meals and building the grocery list.

## How it works
1. **Week** tab: each day has four meal slots — breakfast, lunch, dinner and snack. Tap "Add a dish" in any slot. Use the arrows in the header to plan this week, next week or any week.
2. Type the dish name. The app searches your dish list first.
3. Dish found: tick what you have at home; the missing ingredients go to the grocery list.
4. Dish not found: save it once as a new dish (name, meal, ingredients), then run the same check.
5. Tap a planned slot to **edit** it: re-tick what you have, change the dish, or remove it. The grocery list updates to match — items you no longer need are dropped (unless another meal still needs them, you added them by hand, or you already bought them).
6. **Groceries** tab: items grouped by aisle, tick off as you shop, add extras by hand.
7. **Dishes** tab: browse, filter and delete saved dishes.

Six sample dishes are added on first launch; delete them from the Dishes tab.

## Build
Open this folder in Android Studio (Koala or newer) and let it sync, then run on a device or emulator (Android 8.0+).
From the command line: `./gradlew assembleDebug` (needs JDK 17 and an Android SDK; point `local.properties` at it with `sdk.dir=...`).

## Test
`./gradlew test` runs the JVM unit tests: aisle guessing and date helpers (plain JUnit), plus DAO and Repository behavior (Robolectric + in-memory Room).

## Coverage policy
Line coverage of the app logic (`data/` plus the pure helpers in `ui/Util.kt`) must stay at **97% or higher — the goal is 100%** (currently 100%). The Compose screens are exercised on-device and visible in `./gradlew createDebugUnitTestCoverageReport`, but they are not part of the gate.

- `./gradlew coverageGate` — runs the unit tests and **fails below the threshold**; also wired into `check` and the git pre-commit hook
- `./gradlew coverageReport` — XML + HTML reports in `app/build/reports/jacoco/coverageReport/`
- Override for local experiments: `./gradlew coverageGate -PcoverageMin=0.90`

The pre-commit hook lives in `.githooks/pre-commit`; enable it once with `git config core.hooksPath .githooks` (commits are then blocked unless tests pass and coverage clears the bar; skip once with `--no-verify`, discouraged).

Note: Robolectric loads app classes in a sandbox that bypasses agent-based JaCoCo coverage, so the build offline-instruments the classes instead (see `instrumentForCoverage` in `app/build.gradle.kts`). Without that, all Robolectric tests would silently report 0%.

## Layout
- `data/` Room entities, DAO, repository (aisle guessing, seed data)
- `ui/` theme, shared components, navigation and the six screens
