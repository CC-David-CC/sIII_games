package com.ksu.phonegames.probe;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import com.ksu.phonegames.core.ArcadeView;

/** Test-only. Read the public bookmark before each draw. Keep data in
 * memory and report after play so status IPC cannot stall the UI thread. */
public final class ScreenTrace implements ViewTreeObserver.OnDrawListener {
    private final ArcadeView game;
    private final Bundle state = new Bundle();
    private final StringBuilder log = new StringBuilder();
    private String previous;

    private ScreenTrace(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        game = (ArcadeView) content.getChildAt(0);
        game.getViewTreeObserver().addOnDrawListener(this);
    }

    public static ScreenTrace attach(Instrumentation test, Activity activity) {
        ScreenTrace[] trace = new ScreenTrace[1];
        test.runOnMainSync(() -> trace[0] = new ScreenTrace(activity));
        return trace[0];
    }

    @Override public void onDraw() {
        game.save(state);
        String page = state.getString("page");
        if (page == null || page.equals(previous)) return;
        log.append(System.nanoTime()).append(' ').append(page).append(',');
        previous = page;
    }

    public void finish(Instrumentation test) {
        test.runOnMainSync(() -> game.getViewTreeObserver().removeOnDrawListener(this));
        if (log.length() == 0) throw new AssertionError("No screen changes observed");
        Bundle result = new Bundle();
        result.putString("arcadeDraws", log.toString());
        test.sendStatus(2, result);
        // Let the final presentation fence retire before instrumentation exits.
        android.os.SystemClock.sleep(1200);
    }
}
