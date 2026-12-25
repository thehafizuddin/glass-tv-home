package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

/**
 * Zikir button on the home screen. Off by default.
 * Plays Quran recitation audio only (no picture): Abdulghani Abdullah (Malaysia), Hafs from Asim, murattal,
 * surahs in order, looping. Audio comes from Assabile (https://www.assabile.com). Turning it off stops the
 * player and releases it.
 */
public final class ZikirPlayer {
    private static final String TAG = "TvHome.Zikir";
    private static final String PREFS = "zikir_player";
    private static final String KEY_ON = "on";

    /** Surahs in order: Al-Fatihah, Al-Baqarah, Al-Ma'idah, Al-An'am, Al-Mulk, Al-A'la, Ash-Shams, Al-Layl... */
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
    private static int index;
    private static int failures;

    private ZikirPlayer() {
    }

    public static boolean isOn(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false);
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

    public static void start(Activity activity) {
        stop();
        index = 0;
        failures = 0;
        play(0);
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
            mp.setOnCompletionListener(done -> {
                index = (index + 1) % TRACKS.length;
                play(index);
            });
            mp.setOnErrorListener((err, what, extra) -> {
                Log.w(TAG, "Track " + track + " failed: " + what + "/" + extra);
                failures++;
                if (failures < TRACKS.length) {
                    index = (index + 1) % TRACKS.length;
                    play(index);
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
