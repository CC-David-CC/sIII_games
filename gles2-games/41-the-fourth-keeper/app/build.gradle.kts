plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.10"
}

android {
    namespace = "com.ksu.phonegames.keeper41"
    compileSdk = 36
    useLibrary("android.test.runner", false)
    useLibrary("android.test.base", false)

    defaultConfig {
        applicationId = "com.ksu.phonegames.keeper41"
        if (project.hasProperty("tourTest")) applicationIdSuffix = ".tour"
        minSdk = 25
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
}

// Public solution schedules drive taps only in the isolated instrumentation APK.
android.sourceSets.getByName("androidTest").assets.srcDir("../tests/solutions")
