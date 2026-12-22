plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.repwise.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ironcue.app"
        minSdk = 26
        targetSdk = 36
        // CI store builds pass a rising number (every Play upload needs a higher versionCode).
        versionCode = System.getenv("IRONCUE_VERSION_CODE")?.toIntOrNull() ?: 10
        versionName = "1.0.0"
        // Push notifications (Firebase Cloud Messaging). CI passes these from GitHub secrets; without them push is off.
        fun env(name: String) = (System.getenv(name) ?: "").replace("\"", "")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${env("FIREBASE_APP_ID")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${env("FIREBASE_API_KEY")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${env("FIREBASE_PROJECT_ID")}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${env("FIREBASE_SENDER_ID")}\"")
    }

    // Store builds: -Pironcue.store=true. The Play upload key comes from environment variables
    // (IRONCUE_UPLOAD_KEYSTORE = path to the .jks, IRONCUE_UPLOAD_STORE_PASSWORD, IRONCUE_UPLOAD_KEY_ALIAS,
    // IRONCUE_UPLOAD_KEY_PASSWORD) and is never committed.
    val storeBuild = project.findProperty("ironcue.store")?.toString() == "true"
    val uploadKeystore = System.getenv("IRONCUE_UPLOAD_KEYSTORE")?.takeIf { it.isNotBlank() }

    signingConfigs {
        // A fixed test key in the repo, so each CI build installs over the last one (keeps your data).
        // Test builds only: the Play Store upload key is separate and never committed.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = System.getenv("IRONCUE_UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("IRONCUE_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("IRONCUE_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Testing tools (sample workouts, Pro test switch) only exist in debug builds.
            buildConfigField("boolean", "TEST_TOOLS", "true")
            // Picture tour on the CI emulator only: a pretend server with sample people. Empty everywhere else.
            buildConfigField("String", "TEST_API", "\"${(System.getenv("IRONCUE_TEST_API") ?: "").replace("\"", "")}\"")
        }
        release {
            isMinifyEnabled = false
            // Never in release builds, so a store upload can't ship the Pro test switch by mistake.
            buildConfigField("boolean", "TEST_TOOLS", "false")
            buildConfigField("String", "TEST_API", "\"\"")
            signingConfig = when {
                uploadKeystore != null -> signingConfigs.getByName("upload")
                storeBuild -> throw GradleException("Store build needs the upload key: set IRONCUE_UPLOAD_KEYSTORE and its passwords.")
                else -> signingConfigs.getByName("debug") // local sideload testing only
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Keep the .tflite model uncompressed so it can be memory-mapped.
    androidResources { noCompress += "tflite" }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Splash screen (Android 12+ system splash, backported to older versions)
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Sign in with Google via Credential Manager
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.play:review-ktx:2.0.2")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")   // push: friends training now (no analytics)   // Play In-App Review (rating prompt)
    implementation("com.google.zxing:core:3.5.3")   // QR codes for crew invites (encoding only)
    // WebSocket for live "train together" sessions
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // On-device starting-weight model
    implementation("org.tensorflow:tensorflow-lite:2.16.1")

    // Google Play Billing (Ironcue Pro subscriptions)
    implementation("com.android.billingclient:billing:8.3.0")
    // Home-screen widget
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Optional Health Connect sync (writes workouts and bodyweight)
    implementation("androidx.health.connect:connect-client:1.1.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
