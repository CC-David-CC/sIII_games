plugins {
    id("com.android.application") version "8.13.2"
}

android {
    namespace = "com.ksu.arcade.wallpaper"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ksu.arcade.wallpaper"
        minSdk = 25
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Render the illustration at build time to keep startup light on the S III.
val art = layout.buildDirectory.dir("generated/harbor/res")
val paintHarbor by tasks.registering(Exec::class) {
    val painter = rootProject.file("art/Harbor.java")
    inputs.file(painter)
    outputs.dir(art)
    commandLine("${System.getProperty("java.home")}/bin/java", "-Djava.awt.headless=true",
        painter.absolutePath, art.get().asFile.absolutePath)
}
android.sourceSets.getByName("main").res.srcDir(art)
tasks.named("preBuild") { dependsOn(paintHarbor) }
