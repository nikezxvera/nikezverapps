plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.mapsandcats"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.mapsandcats"
        minSdk = 24
        targetSdk = 35
        versionCode = 23
        versionName = "3.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }   // phones only: keeps the native map from bloating the APK
    }
    kotlinOptions { jvmTarget = "17" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Release signing key comes from outside the repo (private nikezverapps-keys, via CI secrets). Without it, no release APK is built.
    val ksPath = System.getenv("MAPSANDCATS_KEYSTORE_PATH")
    val ksPass = System.getenv("MAPSANDCATS_KEY_PASSWORD")
    signingConfigs {
        if (ksPath != null && ksPass != null) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = ksPass
                keyAlias = "mapsandcats"
                keyPassword = ksPass
            }
        }
    }
    // Release builds run "lint vital", which reads the copied web files without declaring that; Gradle 8 then refuses the build.
    // The web app is not Android UI code, so skip lint on release builds.
    lint { checkReleaseBuilds = false }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("web"))
}

// Bundle the PWA (repo root) into the APK so it runs offline.
val copyWeb by tasks.registering(Copy::class) {
    from(rootProject.projectDir.parentFile) {
        include("index.html", "app.css", "app.js", "icons.js", "sheet.js", "roll.js", "glide.js", "placenames.js", "streak.js", "festive.js", "commute.js", "navcore.js", "savecode.js", "progress.js", "manifest.webmanifest", "favicon-*.png", "icon-*.png", "version.json", "vendor/**", "assets/**")
        exclude("assets/logo/logo-1024.png", "assets/logo/source.jpg")   // artwork originals, never shown in the app
    }
    into(layout.buildDirectory.dir("web"))
}
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach { dependsOn(copyWeb) }

dependencies {
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("org.maplibre.gl:android-sdk:13.8.0")   // the native map, same engine as the web map
    implementation("androidx.car.app:app:1.4.0")   // Android Auto: navigation templates and the car's drawing surface
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}
