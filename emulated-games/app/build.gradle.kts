// SPDX-License-Identifier: GPL-2.0-only
plugins { id("com.android.application") version "8.13.2" }

val tour = providers.gradleProperty("tourTest").isPresent
val systems = providers.gradleProperty("systems").isPresent
val cartridges = rootProject.file(if (systems) "systems.tsv" else "cartridges.tsv").readLines()
    .filter { it.isNotBlank() }.map { it.split('\t') }

android {
    namespace = "com.ksu.cartridge"
    compileSdk = 36
    defaultConfig {
        minSdk = 25
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }
    packaging { jniLibs { keepDebugSymbols += "**/libretro.so" } }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    flavorDimensions += "game"
    for (row in cartridges) {
        val (flavor, folder, title, digest, color) = row
        productFlavors.create(flavor) {
            dimension = "game"
            applicationId = "com.ksu.cartridge." + flavor + if (tour) ".tour" else ""
            resValue("string", "title", title + if (tour) " Test" else "")
            buildConfigField("String", "SYSTEM", "\"" + (if (systems) folder else "GB") + "\"")
            buildConfigField("boolean", "PAL", (systems && row[6] == "PAL").toString())
            buildConfigField("String", "ROM_SHA", "\"$digest\"")
            buildConfigField("boolean", "TOUR", tour.toString())
            buildConfigField("boolean", "BATTERY", (row[6] == "yes").toString())
            buildConfigField("String", "PROFILE", "\"${row[5]}\"")
            buildConfigField("int", "ACCENT", "0xff$color")
            buildConfigField("String", "TITLE", "\"$title\"")
        }
        if (systems) {
            sourceSets.getByName(flavor).assets.srcDir(rootProject.file("build/ports/assets/$flavor"))
            sourceSets.getByName(flavor).jniLibs.srcDir(rootProject.file("build/engines/$folder"))
            continue
        }
        val assetsDir = layout.buildDirectory.dir("generated/roms/$flavor")
        val source = rootProject.file("originals/$folder")
        val prepare = tasks.register<Exec>("verify" + flavor.replaceFirstChar { it.uppercase() } + "Cartridge") {
            val script = rootProject.file("prepare.py")
            val notice = file("src/$flavor/ASTRA.txt")
            inputs.file(notice)
            inputs.dir(source)
            inputs.file(script)
            inputs.property("digest", digest)
            outputs.dir(assetsDir)
            commandLine("python3", script, source, assetsDir.get().asFile, digest, notice)
        }
        sourceSets.getByName(flavor).assets.srcDir(assetsDir)
        tasks.matching { it.name.startsWith("merge" + flavor.replaceFirstChar { c -> c.uppercase() }) && it.name.endsWith("Assets") }.configureEach { dependsOn(prepare) }
    }
    if (systems) {
        val consoles = tasks.register<Exec>("assembleConsoleEngines") {
            commandLine("bash", rootProject.file("native/console.sh"))
        }
        sourceSets.getByName("main").jniLibs.srcDir(rootProject.file("build/ports/bridge"))
        tasks.named("preBuild") { dependsOn(consoles) }
        tasks.matching { it.name.startsWith("merge") && (it.name.endsWith("Assets") || it.name.endsWith("JniLibFolders")) }
            .configureEach { dependsOn(consoles) }
    } else {
        val engine = tasks.register<Exec>("assembleCartridgeEngine") {
            inputs.dir(rootProject.file("native"))
            outputs.dir(rootProject.file("build/libs"))
            commandLine(rootProject.file("native/build.sh"))
        }
        sourceSets.getByName("main").jniLibs.srcDir(rootProject.file("build/libs"))
        tasks.named("preBuild") { dependsOn(engine) }
    }
}
