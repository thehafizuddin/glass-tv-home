package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

/**
 * Zikir button on the home screen. Off by default.
 * Plays the chosen YouTube video through YouTube's official embed player, inside a tiny hidden WebView.
 * Turning it off removes the WebView, which stops playback.
 */
public final class ZikirPlayer {
    private static final String TAG = "TvHome.Zikir";
    private static final String PREFS = "zikir_player";
    private static final String KEY_ON = "on";

    /** YouTube video id to embed when Zikir is turned on. */
    public static final String VIDEO_ID = "Coy3n4RX8QQ";

    private static WebView webView;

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

    @SuppressLint("SetJavaScriptEnabled")
    public static void start(Activity activity) {
        stop();
        try {
            WebView view = new WebView(activity);
            WebSettings settings = view.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setMediaPlaybackRequiresUserGesture(false);
            view.setWebChromeClient(new WebChromeClient());
            String html = "<html><body style=\"margin:0;background:#000\">"
                    + "<iframe width=\"100%\" height=\"100%\" frameborder=\"0\" allow=\"autoplay\" "
                    + "src=\"https://www.youtube.com/embed/" + VIDEO_ID
                    + "?autoplay=1&loop=1&playlist=" + VIDEO_ID + "&playsinline=1\"></iframe>"
                    + "</body></html>";
            view.loadDataWithBaseURL("https://www.youtube.com/", html, "text/html", "utf-8", null);
            // A 1x1 view keeps the page alive and playing without showing a picture on the home screen.
            ViewGroup root = activity.findViewById(android.R.id.content);
            root.addView(view, new FrameLayout.LayoutParams(1, 1));
            webView = view;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not start the Zikir player", e);
            stop();
        }
    }

    public static void stop() {
        if (webView != null) {
            WebView view = webView;
            webView = null;
            view.stopLoading();
            view.loadUrl("about:blank");
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            view.destroy();
        }
    }
}
