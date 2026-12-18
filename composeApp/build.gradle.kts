import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
}

room {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            // Multiplatform system-back handling (androidx.compose.ui.backhandler.BackHandler).
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.8.2")
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(compose.materialIconsExtended)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.okio)
            // Room KMP: schema + DAOs live in commonMain; platform SQLite drivers
            // (framework on Android, the OS's sqlite3 on iOS) keep the APK lean.
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.framework)
        }
        androidMain.dependencies {
            implementation(compose.uiTooling)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.work.runtime)
            implementation(libs.androidx.media)
            implementation(libs.androidx.glance.appwidget)
            implementation(libs.androidx.glance.material3)
            // PDF text extraction (Android-only; text-layer PDFs → nibbles).
            implementation(libs.pdfbox.android)
            // Native PDF viewer (Jetpack, Drive-derived): rendered pages + search +
            // select/copy. API 28+; gated at runtime, with text extraction as the fallback.
            // The fragment carries the full Drive-like chrome; it needs an AppCompat-themed
            // host, so PdfActivity (and only it) is an AppCompatActivity.
            implementation(libs.androidx.pdf.viewer)
            implementation(libs.androidx.pdf.viewer.fragment)
            implementation(libs.androidx.appcompat)
            // pdf-viewer's chrome (search box, slider, snackbar, FAB) is built from Material
            // Components, so PdfActivity's host theme must descend from Theme.Material3.
            implementation(libs.android.material)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
    }
}

dependencies {
    // Room's KSP processor runs once per target that compiles the schema.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosX64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.nibble.app.resources"
    generateResClass = auto
}

android {
    namespace = "com.nibble.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    // androidx.pdf (beta01) requires compiling against SDK extension level 19+. The
    // android-36 base is only ext 17; the android-36.1 minor platform carries ext 20,
    // so compile against that (installed as platforms/android-36.1).
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.nibble.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        // Sign the release with the debug key so it installs for local testing.
        create("release") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
