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
 * Plays Quran recitation audio only (no picture): Mishary Alafasy, Hafs from Asim, murattal, all 114 surahs.
 * The chosen surah repeats. Audio comes from quran.com (Mishary Alafasy, murattal).
 */
public final class ZikirPlayer {
    private static final String TAG = "TvHome.Zikir";
    private static final String PREFS = "zikir_player";
    private static final String KEY_ON = "on";
    private static final String KEY_SURAH = "surah";

    private static final String[] NAMES = {
            "Al-Fatihah", "Al-Baqarah", "Ali 'Imran", "An-Nisa", "Al-Ma'idah",
            "Al-An'am", "Al-A'raf", "Al-Anfal", "At-Tawbah", "Yunus",
            "Hud", "Yusuf", "Ar-Ra'd", "Ibrahim", "Al-Hijr",
            "An-Nahl", "Al-Isra", "Al-Kahf", "Maryam", "Taha",
            "Al-Anbya", "Al-Hajj", "Al-Mu'minun", "An-Nur", "Al-Furqan",
            "Ash-Shu'ara", "An-Naml", "Al-Qasas", "Al-'Ankabut", "Ar-Rum",
            "Luqman", "As-Sajdah", "Al-Ahzab", "Saba", "Fatir",
            "Ya-Sin", "As-Saffat", "Sad", "Az-Zumar", "Ghafir",
            "Fussilat", "Ash-Shuraa", "Az-Zukhruf", "Ad-Dukhan", "Al-Jathiyah",
            "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujurat", "Qaf",
            "Adh-Dhariyat", "At-Tur", "An-Najm", "Al-Qamar", "Ar-Rahman",
            "Al-Waqi'ah", "Al-Hadid", "Al-Mujadila", "Al-Hashr", "Al-Mumtahanah",
            "As-Saf", "Al-Jumu'ah", "Al-Munafiqun", "At-Taghabun", "At-Talaq",
            "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haqqah", "Al-Ma'arij",
            "Nuh", "Al-Jinn", "Al-Muzzammil", "Al-Muddaththir", "Al-Qiyamah",
            "Al-Insan", "Al-Mursalat", "An-Naba", "An-Nazi'at", "'Abasa",
            "At-Takwir", "Al-Infitar", "Al-Mutaffifin", "Al-Inshiqaq", "Al-Buruj",
            "At-Tariq", "Al-A'la", "Al-Ghashiyah", "Al-Fajr", "Al-Balad",
            "Ash-Shams", "Al-Layl", "Ad-Duhaa", "Ash-Sharh", "At-Tin",
            "Al-'Alaq", "Al-Qadr", "Al-Bayyinah", "Az-Zalzalah", "Al-'Adiyat",
            "Al-Qari'ah", "At-Takathur", "Al-'Asr", "Al-Humazah", "Al-Fil",
            "Quraysh", "Al-Ma'un", "Al-Kawthar", "Al-Kafirun", "An-Nasr",
            "Al-Masad", "Al-Ikhlas", "Al-Falaq", "An-Nas",
    };

    private static final String[] TRACKS = {
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/1.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/2.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/3.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/4.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/5.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/6.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/7.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/8.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/9.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/10.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/11.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/12.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/13.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/14.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/15.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/16.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/17.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/18.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/19.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/20.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/21.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/22.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/23.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/24.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/25.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/26.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/27.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/28.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/29.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/30.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/31.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/32.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/33.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/34.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/35.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/36.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/37.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/38.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/39.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/40.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/41.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/42.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/43.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/44.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/45.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/46.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/47.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/48.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/49.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/50.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/51.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/52.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/53.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/54.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/55.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/56.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/57.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/58.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/59.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/60.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/61.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/62.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/63.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/64.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/65.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/66.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/67.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/68.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/69.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/70.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/71.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/72.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/73.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/74.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/75.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/76.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/77.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/78.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/79.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/80.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/81.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/82.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/83.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/84.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/85.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/86.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/87.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/88.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/89.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/90.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/91.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/92.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/93.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/94.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/95.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/96.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/97.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/98.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/99.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/100.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/101.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/102.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/103.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/104.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/105.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/106.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/107.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/108.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/109.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/110.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/111.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/112.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/113.mp3",
            "https://download.quranicaudio.com/qdc/mishari_al_afasy/murattal/114.mp3",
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
                .setTitle("Pilih surah (Mishary Alafasy)")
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
