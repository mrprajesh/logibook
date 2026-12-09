import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Machine-specific paths (SDK, NDK, CMake, whisper.cpp checkout) live in local.properties.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val whisperDir: String = localProps.getProperty("whisper.dir")
    ?: error("Add whisper.dir=/path/to/whisper.cpp to local.properties")

android {
    namespace = "app.logibook"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    localProps.getProperty("ndk.path")?.let { ndkPath = it }
    ndkVersion = localProps.getProperty("ndk.version") ?: "28.2.13676358"

    defaultConfig {
        applicationId = "com.ycla.logibook"
        minSdk = 29
        targetSdk = 36
        versionCode = 20
        versionName = "1.1"

        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                // whisper is unusably slow at -O0, so always build it optimised, even for debug.
                arguments += listOf("-DWHISPER_DIR=$whisperDir", "-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_static")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    // Release key and passwords come from local.properties (never committed). It is the same key
    // the app was first installed with, so release APKs update existing installs without data loss.
    signingConfigs {
        localProps.getProperty("release.storeFile")?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = localProps.getProperty("release.storePassword")
                keyAlias = localProps.getProperty("release.keyAlias")
                keyPassword = localProps.getProperty("release.keyPassword")
            }
        }
        // Google Play upload key (Play re-signs with its own app signing key). Play rejects the
        // debug-derived key above, so Play builds use this one: ./gradlew bundlePlay
        localProps.getProperty("upload.storeFile")?.let { path ->
            create("upload") {
                storeFile = file(path)
                storePassword = localProps.getProperty("upload.storePassword")
                keyAlias = localProps.getProperty("upload.keyAlias")
                keyPassword = localProps.getProperty("upload.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Same as release, signed with the Play upload key. Sideloaded APKs keep using release.
        create("play") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.findByName("upload")
            matchingFallbacks += "release"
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
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.9.1")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM tests (android.jar only has stubs).
    testImplementation("org.json:json:20240303")
}
