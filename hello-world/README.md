# Hello World Android App

This is the regular Hello World Android application for the Surface 16 (2) development setup.

## Project Configuration

- Language: Kotlin (`org.jetbrains.kotlin.android` plugin `2.3.10`)
- Build system: Gradle wrapper, Gradle `8.13`
- Android Gradle Plugin: `8.13.2`
- Application ID: `com.ksu.phonegames.helloworld`
- Main activity: `com.ksu.phonegames.helloworld.MainActivity`
- Compile SDK: `36`
- Target SDK: `36`
- Build-Tools: `35.0.0`
- Minimum SDK: `25`
- Java/JDK: JDK 17 (`sourceCompatibility`, `targetCompatibility`, and Kotlin JVM toolchain)

## Surface 16-2 Setup

This setup is verified for Ubuntu Linux on the Surface 16 (2) as user `dflanag3`.

- JDK 17: `/usr/lib/jvm/java-17-openjdk-amd64`
- Android SDK: `~/Android/Sdk`
- Android SDK Platform: `36`
- Android SDK Build-Tools: `35.0.0`

The existing `local.properties` references the Android SDK:

```properties
sdk.dir=/home/dflanag3/Android/Sdk
```

Verify the JDK and device connection:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export PATH="$JAVA_HOME/bin:$HOME/Android/Sdk/platform-tools:$PATH"
java -version
adb version
adb devices -l
```

## Rebuild

From the project root, run the Gradle wrapper task:

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Install and Launch on Phone Serial 751ddf46

List connected devices:

```bash
adb devices -l
```

Install the debug APK:

```bash
adb -s 751ddf46 install -r app/build/outputs/apk/debug/app-debug.apk
```

Launch the regular Hello World app:

```bash
adb -s 751ddf46 shell am start -W -n com.ksu.phonegames.helloworld/.MainActivity
```

Verify that `Hello, World!` appears on the phone screen after launch.
