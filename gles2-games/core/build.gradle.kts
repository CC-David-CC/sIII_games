plugins {
    id("com.android.library") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.10"
}

// Each standalone game includes this library. Isolate generated classes so
// concurrent game builds never overwrite one another.
layout.buildDirectory.set(rootProject.layout.projectDirectory.dir("build/shared-core"))

android {
    namespace = "com.ksu.phonegames.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 25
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
    testImplementation("junit:junit:4.13.2")
}
