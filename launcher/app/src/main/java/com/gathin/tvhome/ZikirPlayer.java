package com.gathin.tvhome;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

import java.io.IOException;

/**
 * Zikir / Quran audio for the home screen. Off by default.
 * STREAM_URL stays empty until the recording's licence is confirmed by the owner.
 */
public final class ZikirPlayer {
    private static final String TAG = "TvHome.Zikir";
    private static final String PREFS = "zikir_player";
    private static final String KEY_ON = "on";

    public static final String STREAM_URL = "";

    private static MediaPlayer player;

    private ZikirPlayer() {
    }

    public static boolean isOn(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false);
    }

    /** Flips the saved state, starts or stops playback, and returns the new state. */
    public static boolean toggle(Context ctx) {
        boolean next = !isOn(ctx);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, next).apply();
        if (next) {
            start();
        } else {
            stop();
        }
        return next;
    }

    public static void start() {
        if (STREAM_URL.isEmpty()) {
            Log.w(TAG, "No stream URL set; nothing to play");
            return;
        }
        stop();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            player.setDataSource(STREAM_URL);
            player.setLooping(true);
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnErrorListener((mp, what, extra) -> {
                Log.w(TAG, "Playback error " + what + "/" + extra);
                stop();
                return true;
            });
            player.prepareAsync();
        } catch (IOException | IllegalStateException e) {
            Log.w(TAG, "Could not start playback", e);
            stop();
        }
    }

    public static void stop() {
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
                // Not prepared yet; release below is still safe.
            }
            player.release();
            player = null;
        }
    }
}
