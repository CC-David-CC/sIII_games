// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.media.AudioManager;

public final class Play extends Activity {
    private Deck deck;
    private AudioManager audio;
    private boolean active;
    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        if (change < 0 && active && deck != null) deck.pause();
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        audio = (AudioManager)getSystemService(AUDIO_SERVICE);
        deck = new Deck(this);
        setContentView(deck);
        fullscreen();
    }

    void notice() {
        try (java.io.InputStream source = getAssets().open("ASTRA.txt")) {
            byte[] bytes = new byte[source.available()];
            new java.io.DataInputStream(source).readFully(bytes);
            new android.app.AlertDialog.Builder(this).setTitle("Astra · Technical test only")
                .setMessage(new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
                .setPositiveButton("Close", null).show();
        } catch (java.io.IOException e) {
            deck.notice("Source information unavailable");
        }
    }

    void fullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    void music(boolean on) {
        if (on) audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        else audio.abandonAudioFocus(focus);
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        fullscreen();
        deck.enter();
    }

    @Override protected void onPause() {
        active = false;
        deck.leave();
        music(false);
        super.onPause();
    }

    @Override protected void onDestroy() {
        deck.session.close();
        super.onDestroy();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) fullscreen();
        else if (active && deck != null) deck.pause();
    }

    @Override public void onBackPressed() { deck.back(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        return deck != null && deck.key(e) || super.dispatchKeyEvent(e);
    }
}
