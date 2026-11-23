plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.repwise.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.repwise.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.9.0"
        // Testing tools (sample workouts, Pro test switch). Store uploads build with -Prepwise.store=true to hide them.
        buildConfigField("boolean", "TEST_TOOLS", (project.findProperty("repwise.store")?.toString() != "true").toString())
    }

    signingConfigs {
        // A fixed test key in the repo, so each CI build installs over the last one (keeps your data).
        // Test builds only: the Play Store upload key is separate and never committed.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Debug signing so you can sideload a release build for testing. Replace before Play Store.
            signingConfig = signingConfigs.getByName("debug")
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

    // On-device starting-weight model
    implementation("org.tensorflow:tensorflow-lite:2.16.1")

    // Google Play Billing (RepWise Pro subscriptions)
    implementation("com.android.billingclient:billing:8.3.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
