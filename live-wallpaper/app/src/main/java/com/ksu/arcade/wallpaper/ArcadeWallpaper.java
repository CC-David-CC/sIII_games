package com.ksu.arcade.wallpaper;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.util.Log;
import android.view.SurfaceHolder;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.concurrent.CountDownLatch;

/** Each system preview or home screen owns an independent surface and clock. */
public final class ArcadeWallpaper extends WallpaperService {
    private static final int TARGET_FPS = 15;

    @Override public Engine onCreateEngine() { return new HarborEngine(); }

    private final class HarborEngine extends Engine {
        private final HandlerThread thread = new HandlerThread("Harbor");
        private Handler render;
        private final Window window = new Window();
        private volatile boolean shown;
        private volatile float offset;

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false);
            thread.start();
            render = new Handler(thread.getLooper());
        }

        @Override public void onOffsetsChanged(float x, float y, float dx, float dy, int px, int py) {
            offset = Math.max(0, Math.min(1, x));
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            render.post(() -> {
                if (window.surface == EGL14.EGL_NO_SURFACE) {
                    try {
                        window.open(holder);
                    } catch (RuntimeException failure) {
                        Log.e("Harbor", "Could not start wallpaper", failure);
                        window.close();
                        return;
                    }
                }
                window.loop();
            });
        }

        @Override public void onVisibilityChanged(boolean visible) {
            shown = visible;
            render.post(window::loop);
        }

        // The holder remains valid only until the destruction callback returns.
        private void finishDrawing() {
            CountDownLatch released = new CountDownLatch(1);
            if (!render.post(() -> {
                try { window.close(); } finally { released.countDown(); }
            })) return;
            boolean interrupted = false;
            for (;;) {
                try { released.await(); break; }
                catch (InterruptedException ignored) { interrupted = true; }
            }
            if (interrupted) Thread.currentThread().interrupt();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            finishDrawing();
            super.onSurfaceDestroyed(holder);
        }

        @Override public void onDestroy() {
            shown = false;
            finishDrawing();
            thread.quitSafely();
            super.onDestroy();
        }

        @Override protected void dump(String prefix, FileDescriptor fd, PrintWriter out, String[] args) {
            super.dump(prefix, fd, out, args);
            out.println(prefix + "Harbor visible=" + shown + " frames=" + window.frames +
                " offset=" + offset + " size=" + window.width + "x" + window.height);
        }

        private final class Window implements Runnable {
            private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
            private EGLContext context = EGL14.EGL_NO_CONTEXT;
            private EGLSurface surface = EGL14.EGL_NO_SURFACE;
            private Seascape scene;
            private volatile int width, height;
            private volatile long frames;
            private long startedMs, frameIndex;
            private double startSeconds;
            private double seconds = 2.6;

            private void require(boolean result) {
                if (!result) throw new IllegalStateException("EGL error " + EGL14.eglGetError());
            }

            void open(SurfaceHolder holder) {
                display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                int[] version = new int[2];
                require(EGL14.eglInitialize(display, version, 0, version, 1));
                int[] attrs = {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE};
                EGLConfig[] config = new EGLConfig[1];
                int[] value = new int[1];
                require(EGL14.eglChooseConfig(display, attrs, 0, config, 0, 1, value, 0) && value[0] > 0);
                context = EGL14.eglCreateContext(display, config[0], EGL14.EGL_NO_CONTEXT,
                    new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
                surface = EGL14.eglCreateWindowSurface(display, config[0], holder,
                    new int[]{EGL14.EGL_NONE}, 0);
                require(EGL14.eglMakeCurrent(display, surface, surface, context));
                scene = new Seascape(getResources());
            }

            void loop() {
                render.removeCallbacks(this);
                if (scene == null || !shown) return;
                int[] size = new int[1];
                EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0);
                width = size[0];
                EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 0);
                height = size[0];
                startedMs = SystemClock.uptimeMillis();
                startSeconds = seconds;
                frameIndex = 0;
                render.post(this);
            }

            @Override public void run() {
                if (!shown || scene == null) return;
                seconds = startSeconds + (SystemClock.uptimeMillis() - startedMs) / 1000.0;
                scene.draw(width, height, offset, seconds);
                if (!EGL14.eglSwapBuffers(display, surface)) {
                    Log.w("Harbor", "Surface lost " + EGL14.eglGetError());
                    close();
                    return;
                }
                frames++;
                // Absolute deadlines alternate 66 and 67 ms without accumulating drift.
                // Skip missed slots so a stall never queues a burst of frames.
                long elapsedMs = SystemClock.uptimeMillis() - startedMs;
                frameIndex = Math.max(frameIndex + 1, elapsedMs * TARGET_FPS / 1000 + 1);
                long nextMs = startedMs + (frameIndex * 1000 + TARGET_FPS - 1) / TARGET_FPS;
                if (shown) render.postAtTime(this, nextMs);
            }

            void close() {
                render.removeCallbacks(this);
                scene = null;
                if (display == EGL14.EGL_NO_DISPLAY) return;
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface);
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
                EGL14.eglTerminate(display);
                EGL14.eglReleaseThread();
                surface = EGL14.EGL_NO_SURFACE;
                context = EGL14.EGL_NO_CONTEXT;
                display = EGL14.EGL_NO_DISPLAY;
            }
        }
    }
}
