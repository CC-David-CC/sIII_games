#!/usr/bin/env bash
# Scaffold an Android Gradle (Kotlin, ES2) project inside a game directory.
# usage: ./scaffold_game.sh <game_dir> <pkg> "App Name"
set -euo pipefail
ROOT=/home/dflanag3/Projects/phoneGames
GAME_DIR=$(cd "$1" && pwd)
PKG=$2
APP_NAME=$3
SRC=$GAME_DIR/app/src/main/java/com/ksu/phonegames/$PKG

mkdir -p "$SRC" "$GAME_DIR/app/src/main/res/values"
if [ ! -f "$GAME_DIR/gradlew" ]; then
  cp "$ROOT/hello-world/gradlew" "$ROOT/hello-world/gradlew.bat" "$GAME_DIR/"
  cp -r "$ROOT/hello-world/gradle" "$GAME_DIR/"
  cp "$ROOT/hello-world/local.properties" "$GAME_DIR/local.properties"
  cp "$ROOT/hello-world/.gitignore" "$GAME_DIR/.gitignore"
  chmod +x "$GAME_DIR/gradlew"
fi

cat > "$GAME_DIR/settings.gradle.kts" <<SETTINGSEOF
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "$PKG"
include(":app")
SETTINGSEOF

cat > "$GAME_DIR/app/build.gradle.kts" <<BUILDEOF
plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.10"
}

android {
    namespace = "com.ksu.phonegames.$PKG"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ksu.phonegames.$PKG"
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
BUILDEOF

cat > "$GAME_DIR/app/src/main/AndroidManifest.xml" <<MANEOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:label="@string/app_name"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:screenOrientation="portrait">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
MANEOF

cat > "$GAME_DIR/app/src/main/res/values/strings.xml" <<STREOF
<resources>
    <string name="app_name">$APP_NAME</string>
</resources>
STREOF
echo "scaffolded $GAME_DIR (com.ksu.phonegames.$PKG)"
