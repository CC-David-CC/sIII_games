# Keeper’s Harbor

A standalone live wallpaper for the Galaxy S III. A lighthouse turns above the harbor while a ferry and sailboat travel in opposite directions. The darker sky and water leave space for clocks, folder names and the dock. It has no launcher icon, ads, sound, network access or app permission requests. It never reads the games or arranges the home screen.

## Install

Use JDK 17 with Java Desktop, Android SDK 36 and an authorized device running Android 7.1 or later. From this directory, run the following.

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT com.ksu.arcade.wallpaper/.ArcadeWallpaper
```

Tap **Set wallpaper** in the Android preview. To change it later, open the launcher's wallpaper picker and choose another wallpaper.

## How it works

The Gradle task `paintHarbor` uses the JDK to render the original illustration in [Harbor.java](art/Harbor.java). It creates a sky and sea backdrop, a transparent sprite atlas and a picker thumbnail. No artwork download or external image tools are needed. Changing the art or deleting the build directory regenerates these resources.

[Seascape](app/src/main/java/com/ksu/arcade/wallpaper/Seascape.java) draws the background and moving layers in two OpenGL ES 2.0 draw calls. [ArcadeWallpaper](app/src/main/java/com/ksu/arcade/wallpaper/ArcadeWallpaper.java) draws immediately when shown and targets 15 FPS while visible. The render thread sleeps between frames. Deadlines are measured from the start of each visible period so rounding to milliseconds does not accumulate. Late frames skip missed updates. The beam still turns once every 14 seconds. The preview and home screen each have their own render thread and EGL context. Hidden engines cancel scheduled frames. The next visible frame resets the elapsed time origin.

## Device checks

Check the preview, set it and swipe between home pages. Look for about 225 new frames in 15 seconds, a complete beam sweep over 14 seconds, two moving boats, clouds, glints and legible folder labels. The service dump reports visibility, dimensions, offset and submitted frame count. Open a full-screen app and sample twice after the transition. The count should stay fixed until the launcher returns.

```sh
adb shell dumpsys wallpaper
adb shell dumpsys activity service com.ksu.arcade.wallpaper/.ArcadeWallpaper
adb shell dumpsys SurfaceFlinger --latency com.ksu.arcade.wallpaper.ArcadeWallpaper
```

On the Galaxy S III SPH-L710 running Android 7.1.2 at 720 × 1280, version 1.2 averaged 14.88 FPS across 295 SurfaceFlinger presentation intervals in 19.82 seconds. This included the transition into Paint Puddle. The 95th percentile was 82.83 ms and the longest interval was 214.95 ms. With the game in front, the wallpaper reported itself hidden and the submission count stayed at 371 for 17 seconds. Once visible again it averaged 15.02 FPS over 125 presentation intervals in 8.32 seconds.

The earlier 1.0 build averaged 30.15 FPS over 34.8 seconds, and 1.1 updated once per second. The phone was powered over USB, so battery life remains unmeasured.
