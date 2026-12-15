plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("dagger.hilt.android.plugin")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.deseneplay"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.deseneplay"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // JVM target compatibility
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // Opt-in Compose compiler diagnostics: -PcomposeMetrics=<dir>.
        // Absent by default, so no build flag changes for normal work. It writes
        // the skippability tables that docs/PERF.md is measured from:
        //   ./gradlew :app:compileDebugKotlin -PcomposeMetrics=%TEMP%\cx
        // Strong skipping mode was tried and is not available here: Compose
        // compiler 1.5.8 rejects the plugin option outright
        // ("unsupported plugin option ...enableStrongSkippingMode"), so a flag
        // for it would only break the build.
        val metricsDir = (project.findProperty("composeMetrics") as String?)
        if (metricsDir != null) {
            freeCompilerArgs = freeCompilerArgs + listOf(
                "-P",
                "plugin:androidx.compose.compiler.plugins.kotlin:metricsDestination=$metricsDir",
                "-P",
                "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=$metricsDir",
            )
        }
    }
    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                file("proguard-rules.pro")
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.0}"
        }
    }

    lint {
            // REMEDIATION: Enabled release lint checks for quality gate
            checkReleaseBuilds = true
            abortOnError = true
        }

    testOptions {
        // Repositories call android.util.Log; JVM unit tests should no-op it.
        unitTests.isReturnDefaultValues = true
        // Robolectric needs the merged manifest and resources for the Compose
        // profile-flow tests and the Room migration test.
        unitTests.isIncludeAndroidResources = true
    }

    sourceSets {
        getByName("test") {
            // Shared with the device tests: the same real Room harness.
            java.srcDir("src/sharedTest/java")
            // The migration test reads the exported Room schemas.
            resources.srcDir("$projectDir/schemas")
        }
        getByName("androidTest") {
            java.srcDir("src/sharedTest/java")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    implementation(libs.core.ktx)
    implementation(libs.core.splashscreen)

    // The manifest replaces the App Startup provider to drop EmojiCompat's
    // initializer, which spends about 1.5 s of a cold start building the emoji
    // font on a stick. That entry names androidx.startup directly, so the
    // dependency is declared here rather than borrowed from profileinstaller or
    // lifecycle-process, where a version bump could remove it silently and lint
    // would rightly call the manifest broken.
    implementation(libs.startup.runtime)

    implementation("com.google.dagger:hilt-android:2.51.1")
    ksp("com.google.dagger:hilt-android-compiler:2.51.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    // GL effects for the TV player's clarity presets (see ui/tvx/player/ClarityEffect).
    implementation("androidx.media3:media3-effect:1.4.1")

    implementation("io.coil-kt:coil-compose:2.5.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    implementation("androidx.datastore:datastore-preferences:1.1.0")

    // Coroutines (includes flow)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.22")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("io.mockk:mockk:1.13.8")
    // Robolectric runtime tests: the real screens, view model, Room database
    // and the framework SQLite used by the v3 -> v4 migration.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core-ktx:1.5.0")
    testImplementation("org.robolectric:robolectric:4.11.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.5.4")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    // Required so createAndroidComposeRule can launch its host activity in the
    // target (debug) APK, not only in the instrumentation APK.
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.5.4")
    debugImplementation("androidx.compose.ui:ui-tooling:1.5.6")
    debugImplementation("androidx.compose.ui:ui-tooling-preview:1.5.6")

}
