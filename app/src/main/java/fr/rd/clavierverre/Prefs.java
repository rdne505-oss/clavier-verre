package fr.rd.clavierverre;

import android.content.Context;
import android.view.WindowManager;

import java.io.File;

final class Prefs {
    static final String BLUR = "blur", REFRACTION = "refraction", DIM = "dim",
            OPACITY = "opacity", LIVE = "live",
            NUMBERS = "numbers", FLUID = "fluid",
            VIBRATE = "vibrate", AUTOCAPS = "autocaps", DOUBLESPACE = "doublespace",
            HEIGHT = "height", DELAY = "delay",
            SUGGEST = "suggest", AUTOCORRECT = "autocorrect", SOUND = "sound";

    static int get(Context c, String key) {
        if ((key.equals(VIBRATE) || key.equals(AUTOCAPS) || key.equals(DOUBLESPACE)
                || key.equals(HEIGHT) || key.equals(DELAY))
                && !c.getSharedPreferences("reglages", Context.MODE_PRIVATE).contains(key)) {
            return key.equals(HEIGHT) ? 50 : key.equals(DELAY) ? 30 : 1;
        }
        if (key.equals(SUGGEST) || key.equals(AUTOCORRECT) || key.equals(SOUND)) {
            return c.getSharedPreferences("reglages", Context.MODE_PRIVATE)
                    .getInt(key, key.equals(SOUND) ? 0 : 1);
        }
        int fallback = key.equals(BLUR) ? 35 : key.equals(REFRACTION) ? 50
                : key.equals(OPACITY) ? 65 : key.equals(LIVE) || key.equals(NUMBERS) ? 1 : key.equals(FLUID) ? 0 : 25;
        return c.getSharedPreferences("reglages", Context.MODE_PRIVATE).getInt(key, fallback);
    }

    static void set(Context c, String key, int value) {
        c.getSharedPreferences("reglages", Context.MODE_PRIVATE).edit().putInt(key, value).apply();
    }

    // Transparence en direct : demandée, et permise par le téléphone en ce moment.
    static boolean live(Context c) {
        return get(c, LIVE) == 1
                && c.getSystemService(WindowManager.class).isCrossWindowBlurEnabled();
    }

    static File image(Context c) {
        return new File(c.getFilesDir(), "fond");
    }
}
