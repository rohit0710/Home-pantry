plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("jacoco")
}

android {
    namespace = "com.homepantry.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.homepantry.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // Robolectric loads app classes in a sandbox classloader that bypasses
            // the JaCoCo agent AGP attaches, so agent-based coverage would miss all
            // Robolectric tests. Instead the app classes are offline-instrumented
            // (see instrumentForCoverage below) and put on the test classpath ahead
            // of the originals; their probes report through the attached agent.
            all { test ->
                // Only the debug variant is offline-instrumented; prepending those
                // classes to release tests would shadow release classes (internal
                // members are name-mangled per variant, e.g. $app_release).
                if (test.name == "testDebugUnitTest") {
                    test.dependsOn("instrumentForCoverage")
                    test.classpath = files(
                        layout.buildDirectory.dir("classes-jacoco-instrumented"),
                        configurations["coverageAgent"],
                        test.classpath,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Coverage policy: unit tests must keep line coverage of app logic at
// `coverageMin` (default 97%) or higher; the goal is 100%. `coverageGate`
// fails the build below the threshold, runs as part of `check`, and is wired
// into the git pre-commit hook so no commit goes through without it.
// Override for local experiments: -PcoverageMin=0.90
// ---------------------------------------------------------------------------
jacoco {
    toolVersion = "0.8.12"
}

val coverageMinimum = (findProperty("coverageMin") as? String)?.toBigDecimal() ?: BigDecimal("0.97")

/** JaCoCo agent jar (contains the Offline runtime the instrumented classes call). */
val coverageAgent by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
dependencies {
    coverageAgent("org.jacoco:org.jacoco.agent:0.8.12:runtime")
}

val originalClasses = layout.buildDirectory.dir("tmp/kotlin-classes/debug")
val instrumentedClasses = layout.buildDirectory.dir("classes-jacoco-instrumented")

/** Offline-instruments the app classes for unit-test coverage. Class ids are
 *  preserved, so reports are still analyzed against the original classes. */
tasks.register("instrumentForCoverage") {
    dependsOn("compileDebugKotlin")
    inputs.dir(originalClasses)
    outputs.dir(instrumentedClasses)
    doLast {
        val dest = instrumentedClasses.get().asFile
        dest.deleteRecursively()
        dest.mkdirs()
        ant.withGroovyBuilder {
            "taskdef"(
                "name" to "jacocoInstrument",
                "classname" to "org.jacoco.ant.InstrumentTask",
                "classpath" to configurations["jacocoAnt"].asPath,
            )
            "jacocoInstrument"("destdir" to dest.absolutePath) {
                "fileset"("dir" to originalClasses.get().asFile.absolutePath, "includes" to "com/homepantry/app/**")
            }
        }
    }
}

/** What the gate measures: the app's logic layer (data/ plus the pure ui/ helpers).
 *  Room's generated *_Impl classes and R/BuildConfig are not ours to test; the
 *  Compose screens are exercised on-device and reported separately, not gated. */
val coverageClassDirs = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
    include(
        "com/homepantry/app/data/**",
        "com/homepantry/app/ui/UtilKt.class",
    )
}

val coverageExecData = files(
    fileTree(layout.buildDirectory.dir("outputs/unit_test_code_coverage/debugUnitTest")) { include("*.exec") },
    layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"),
)

tasks.register<JacocoReport>("coverageReport") {
    dependsOn("testDebugUnitTest")
    sourceDirectories.setFrom(files("src/main/java"))
    classDirectories.setFrom(coverageClassDirs)
    executionData.setFrom(coverageExecData)
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.register<JacocoCoverageVerification>("coverageGate") {
    dependsOn("testDebugUnitTest")
    sourceDirectories.setFrom(files("src/main/java"))
    classDirectories.setFrom(coverageClassDirs)
    executionData.setFrom(coverageExecData)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = coverageMinimum
            }
        }
    }
}

tasks.named("check") { dependsOn("coverageGate") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
