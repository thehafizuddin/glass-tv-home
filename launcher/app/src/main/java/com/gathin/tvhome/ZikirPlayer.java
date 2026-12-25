package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;
import android.widget.Toast;

/**
 * Zikir button on the home screen. Off by default.
 * Tap: turn on or off. Hold OK: choose a surah from a list.
 * Plays Quran recitation audio only (no picture): Abdulghani Abdullah (Malaysia), Hafs from Asim, murattal.
 * The chosen surah repeats. Audio comes from Assabile (https://www.assabile.com).
 */
public final class ZikirPlayer {
    private static final String TAG = "TvHome.Zikir";
    private static final String PREFS = "zikir_player";
    private static final String KEY_ON = "on";
    private static final String KEY_SURAH = "surah";

    private static final String[] NAMES = {
            "Al-Fatihah", "Al-Baqarah", "Al-Ma'idah", "Al-An'am", "Al-Mulk",
            "Al-A'la", "Ash-Shams", "At-Tin", "An-Nas",
    };

    private static final String[] TRACKS = {
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-001-al-fatiha-228-4399.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-002-al-baqara-228-1068.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-005-al-mai-dah-228-3940.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-006-al-ana-m-228-4108.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-067-al-moulk-228-4701.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-087-al-ala-228-2269.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-091-ash-shams-228-7029.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-095-at-tin-228-5643.mp3",
            "https://media.assabile.com/assabile/recitations_7892537823/mp3/abdulghani-abdullah/abdalghny-abdallh-114-an-nas-228-2559.mp3",
    };

    private static MediaPlayer player;
    private static int failures;

    private ZikirPlayer() {
    }

    public static boolean isOn(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false);
    }

    /** Index of the chosen surah (0 = Al-Fatihah). */
    public static int selected(Context ctx) {
        int i = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_SURAH, 0);
        return (i >= 0 && i < TRACKS.length) ? i : 0;
    }

    /** Flips the saved state, starts or stops playback, and returns the new state. */
    public static boolean toggle(Activity activity) {
        boolean next = !isOn(activity);
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, next).apply();
        if (next) {
            start(activity);
        } else {
            stop();
        }
        return next;
    }

    /** Shows the surah list. Choosing one saves it, turns Zikir on and plays it. onChanged refreshes the button. */
    public static void showPicker(Activity activity, Runnable onChanged) {
        int current = selected(activity);
        new AlertDialog.Builder(activity)
                .setTitle("Pilih surah (Abdulghani Abdullah)")
                .setCancelable(true)
                .setSingleChoiceItems(NAMES, current, (dialog, which) -> {
                    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putInt(KEY_SURAH, which)
                            .putBoolean(KEY_ON, true)
                            .apply();
                    dialog.dismiss();
                    start(activity);
                    Toast.makeText(activity, "Quran: " + NAMES[which], Toast.LENGTH_SHORT).show();
                    if (onChanged != null) {
                        onChanged.run();
                    }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    public static void start(Activity activity) {
        stop();
        failures = 0;
        play(selected(activity));
    }

    private static void play(int track) {
        releasePlayer();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mp.setOnPreparedListener(MediaPlayer::start);
            // The chosen surah repeats until turned off.
            mp.setOnCompletionListener(done -> play(track));
            mp.setOnErrorListener((err, what, extra) -> {
                Log.w(TAG, "Track " + track + " failed: " + what + "/" + extra);
                failures++;
                if (failures < 3) {
                    play(track);
                }
                return true;
            });
            mp.setDataSource(TRACKS[track]);
            mp.prepareAsync();
            player = mp;
        } catch (Exception e) {
            Log.w(TAG, "Could not start the Zikir player", e);
            releasePlayer();
        }
    }

    public static void stop() {
        releasePlayer();
    }

    private static void releasePlayer() {
        if (player != null) {
            MediaPlayer mp = player;
            player = null;
            try {
                mp.reset();
                mp.release();
            } catch (RuntimeException ignored) {
                // Already released.
            }
        }
    }
}
