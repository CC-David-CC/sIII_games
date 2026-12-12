plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.10"
}

android {
    namespace = "com.ksu.phonegames.game42"
    compileSdk = 36
    useLibrary("android.test.runner", false)
    useLibrary("android.test.base", false)

    defaultConfig {
        applicationId = "com.ksu.phonegames.game42"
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

// Host event recordings are test assets only.
android.sourceSets.getByName("androidTest").assets.srcDir("../evidence/tapes")

val testDriver by tasks.registering(Sync::class) {
    from("../tests") { include("Pilot.java", "Workload.java") }
    into(layout.buildDirectory.dir("drivers"))
}
android.sourceSets.getByName("androidTest").java.srcDir("build/drivers")
tasks.matching { it.name == "preDebugAndroidTestBuild" }.configureEach { dependsOn(testDriver) }
