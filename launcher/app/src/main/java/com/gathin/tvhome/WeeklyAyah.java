package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.TimeZone;

/**
 * The daily ayat above the prayer times (weekly_ayah): one of the Quran's 6,236 verses, a new one each
 * day in Malaysian time, with its Uthmani text and Abdullah Muhammad Basmeih's Malay translation from
 * Quran.com. Fetched once a day and kept, so Home shows it at once.
 */
final class WeeklyAyah {
    private static final String TAG = "TvHome.Ayah";
    private static final String API = "https://api.quran.com/api/v4/";
    /** Verses per surah, Al-Fatihah to An-Nas (Hafs count): 6,236 in all, the whole Quran. */
    static final int[] VERSES_PER_SURAH = {7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6};
    static final int TOTAL_VERSES = 6236;
    /** Abdullah Muhammad Basmeih (Malay), Saheeh International (English), Kemenag (Indonesian). */
    private static final int MALAY = 39, ENGLISH = 20, INDONESIAN = 33;

    /** The day's verse: Arabic, translations, and "Al-Baqarah 2:152". */
    static final class Ayah {
        final String arabic, malay, english, indonesian, reference;

        Ayah(String arabic, String malay, String english, String indonesian, String reference) {
            this.arabic = arabic;
            this.malay = malay;
            this.english = english;
            this.indonesian = indonesian != null ? indonesian : "";
            this.reference = reference;
        }

        Ayah(String arabic, String malay, String english, String reference) {
            this(arabic, malay, english, "", reference);
        }

        String translation(String lang) {
            if (AppLanguage.LANG_EN.equals(lang)) {
                return (english != null && !english.isEmpty()) ? english : malay;
            } else if (AppLanguage.LANG_ID.equals(lang)) {
                return (indonesian != null && !indonesian.isEmpty()) ? indonesian : malay;
            }
            return (malay != null && !malay.isEmpty()) ? malay : english;
        }

        String translation(boolean inEnglish) {
            return inEnglish && !english.isEmpty() ? english : malay;
        }
    }

    /**
     * The owner's choice of translation, from the Wallpaper menu: Malay unless set to English. Its key is
     * not the English text's: one name for both, a boolean and a string, crashed Home on its first start.
     */
    static boolean english(Context ctx) {
        return prefs(ctx).getBoolean("show_english", false);
    }

    static void setEnglish(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean("show_english", on).apply();
    }

    /** Whether the owner shows the ayat on Home (Wallpaper menu → Text & ayat); shown unless hidden there. */
    static boolean shown(Context ctx) {
        return !prefs(ctx).getBoolean("hidden", false);
    }

    static void setShown(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean("hidden", !on).apply();
    }

    private WeeklyAyah() {}

    /** Days since 1970 in Malaysian time: the verse changes at midnight. */
    static int day() {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kuala_Lumpur"));
        return (int) ((c.getTimeInMillis() + c.getTimeZone().getOffset(c.getTimeInMillis())) / 86_400_000L);
    }

    /**
     * The verse for a day, from all 6,236. 1997 shares no factor with 6,236, so the days walk through every
     * verse once in 6,236 days, in a mixed order rather than from Al-Fatihah onward.
     */
    static String keyFor(int day) {
        int g = (int) Math.floorMod(day * 1997L, (long) TOTAL_VERSES);
        for (int surah = 0; surah < VERSES_PER_SURAH.length; surah++) {
            if (g < VERSES_PER_SURAH[surah]) {
                return (surah + 1) + ":" + (g + 1);
            }
            g -= VERSES_PER_SURAH[surah];
        }
        return "1:1";
    }

    /** Today's verse from storage, or null when it has not been fetched yet. */
    static Ayah stored(Context ctx) {
        SharedPreferences p = prefs(ctx);
        // A verse kept before English or Indonesian was added lacks it: fetch again, once.
        if (!keyFor(day()).equals(p.getString("key", null))
                || !p.contains("text_english")
                || !p.contains("text_indonesian")
                || p.getString("text_indonesian", "").isEmpty()) {
            return null;
        }
        return read(p);
    }

    static void clearCache(Context ctx) {
        prefs(ctx).edit().remove("key").remove("text_indonesian").apply();
    }

    /** The last verse kept, whatever day it was for: shown while today's is on its way. */
    static Ayah last(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (p.getString("arabic", null) != null) {
            return read(p);
        }
        return new Ayah(
                "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ",
                "Oleh itu ingatlah kamu kepada-Ku, supaya Aku membalas ingat kepada kamu; dan bersyukurlah kamu kepada-Ku dan janganlah kamu kufur.",
                "So remember Me; I will remember you. And be grateful to Me and do not deny Me.",
                "Maka ingatlah kepada-Ku, niscaya Aku ingat kepadamu. Bersyukurlah kepada-Ku, dan janganlah kamu ingkar kepada-Ku.",
                "Al-Baqarah 2:152"
        );
    }

    private static Ayah read(SharedPreferences p) {
        return new Ayah(p.getString("arabic", ""), p.getString("translation", ""), p.getString("text_english", ""),
                p.getString("text_indonesian", ""), p.getString("reference", ""));
    }

    /** Fetches today's verse. Network; never on the UI thread. */
    static Ayah refresh(Context ctx) {
        String key = keyFor(day());
        try {
            JSONObject v = new JSONObject(get(API + "verses/by_key/" + key + "?fields=text_uthmani&translations="
                    + MALAY + "," + ENGLISH + "," + INDONESIAN)).getJSONObject("verse");
            JSONArray trs = v.optJSONArray("translations");
            String malay = "", english = "", indonesian = "";
            for (int i = 0; trs != null && i < trs.length(); i++) {
                JSONObject t = trs.getJSONObject(i);
                String text = t.optString("text").replaceAll("<sup[^>]*>.*?</sup>", "").replaceAll("<[^>]+>", "").trim();
                if (t.optInt("resource_id") == MALAY) malay = text;
                else if (t.optInt("resource_id") == ENGLISH) english = text;
                else if (t.optInt("resource_id") == INDONESIAN) indonesian = text;
            }
            String chapter = key.substring(0, key.indexOf(':'));
            String name = new JSONObject(get(API + "chapters/" + chapter + "?language=ms")).getJSONObject("chapter").optString("name_simple");
            Ayah a = new Ayah(v.optString("text_uthmani"), malay, english, indonesian, name + " " + key);
            prefs(ctx).edit().putString("key", key).putString("arabic", a.arabic).putString("translation", a.malay)
                    .putString("text_english", a.english).putString("text_indonesian", a.indonesian)
                    .putString("reference", a.reference).apply();
            return a;
        } catch (Exception e) {
            Log.w(TAG, "verse " + key + ": " + e.getMessage());
            return null;
        }
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "GlassTV/1.0 (Android TV home screen)");
        try {
            if (c.getResponseCode() != 200) throw new IllegalStateException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16 * 1024];
                int r;
                while ((r = in.read(buf)) > 0) {
                    out.write(buf, 0, r);
                    if (out.size() > 256 * 1024) throw new IllegalStateException("response too large");
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("weekly_ayah", Context.MODE_PRIVATE);
    }
}
