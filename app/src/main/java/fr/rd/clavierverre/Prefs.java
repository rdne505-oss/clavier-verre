package fr.rd.clavierverre;

import android.content.Context;
import android.view.WindowManager;

import java.io.File;

final class Prefs {
    static final String BLUR = "blur", REFRACTION = "refraction", DIM = "dim",
            OPACITY = "opacity", LIVE = "live";

    static int get(Context c, String key) {
        int fallback = key.equals(BLUR) ? 35 : key.equals(REFRACTION) ? 50
                : key.equals(OPACITY) ? 45 : key.equals(LIVE) ? 1 : 25;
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
