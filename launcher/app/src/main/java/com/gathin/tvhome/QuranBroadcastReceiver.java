package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Remote control for the Quran player, from adb (the web remote uses this).
 * Only the shell can send these (the receiver needs the DUMP permission):
 *   am broadcast -a com.gathin.tvhome.QURAN_TOGGLE -p com.gathin.tvhome
 *   am broadcast -a com.gathin.tvhome.QURAN_NEXT -p com.gathin.tvhome
 *   am broadcast -a com.gathin.tvhome.QURAN_PREV -p com.gathin.tvhome
 *   am broadcast -a com.gathin.tvhome.QURAN_SELECT -p com.gathin.tvhome --ei index 1
 * When the audio starts, the home screen is brought to the front, so the
 * "stop when another app opens" rule still holds.
 */
public class QuranBroadcastReceiver extends BroadcastReceiver {
    public static final String ACTION_TOGGLE = "com.gathin.tvhome.QURAN_TOGGLE";
    public static final String ACTION_NEXT = "com.gathin.tvhome.QURAN_NEXT";
    public static final String ACTION_PREV = "com.gathin.tvhome.QURAN_PREV";
    public static final String ACTION_SELECT = "com.gathin.tvhome.QURAN_SELECT";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_TOGGLE.equals(action)) {
            ZikirPlayer.toggle(context);
        } else if (ACTION_NEXT.equals(action)) {
            ZikirPlayer.skip(context, 1);
        } else if (ACTION_PREV.equals(action)) {
            ZikirPlayer.skip(context, -1);
        } else if (ACTION_SELECT.equals(action)) {
            ZikirPlayer.select(context, intent.getIntExtra("index", -1));
        } else {
            return;
        }
        ZikirPlayer.writeStatus(context);
        // Only when the home screen is not already in front: bringing it up again would pause it,
        // and that pause would stop the audio we just started.
        if (ZikirPlayer.isOn(context) && !MainActivity.inFront) {
            Intent home = new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            context.startActivity(home);
        }
    }
}
