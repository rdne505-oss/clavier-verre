package fr.rd.clavierverre;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.view.textservice.TextServicesManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

// Réglages organisés en menu et sous-pages, à la manière des claviers Android.
public class MainActivity extends Activity {
    private static final int HOME = 0, PREFERENCES = 1, THEME = 2, VOICE = 3, ABOUT = 4, CORRECTION = 5;
    private static final int ACCENT = 0xFF8AB4F8, GREY = 0xFF9AA0A6;

    private TextView title, back;
    private LinearLayout list;
    private EditText test;
    private int page = HOME;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = column();
        root.setBackgroundColor(0xFF1F1F23);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return insets;
        });

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(20), dp(20), dp(12));
        back = text("←", 24, Color.WHITE);
        back.setPadding(dp(14), dp(6), dp(14), dp(6));
        back.setOnClickListener(v -> open(HOME));
        header.addView(back);
        title = text("", 24, Color.WHITE);
        title.setPadding(dp(12), 0, 0, 0);
        header.addView(title);
        root.addView(header);

        list = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        test = new EditText(this);
        test.setHint("Essayer le clavier");
        root.addView(test);
        setContentView(root);
        open(state == null ? HOME : state.getInt("page"));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page", page);
    }

    @Override
    public void onBackPressed() {
        if (page != HOME) open(HOME);
        else super.onBackPressed();
    }

    private void open(int next) {
        page = next;
        list.removeAllViews();
        back.setVisibility(page == HOME ? View.GONE : View.VISIBLE);
        InputMethodManager keyboards = getSystemService(InputMethodManager.class);
        switch (page) {
            case PREFERENCES:
                title.setText("Préférences");
                section("Touches");
                toggle("Rangée de chiffres", "Toujours afficher les chiffres", Prefs.NUMBERS);
                slider("Hauteur du clavier", Prefs.HEIGHT);
                slider("Délai de l'appui long", Prefs.DELAY);
                section("Saisie");
                toggle("Majuscules automatiques", "En début de phrase", Prefs.AUTOCAPS);
                toggle("Point automatique", "Double espace pour insérer un point", Prefs.DOUBLESPACE);
                section("Appui sur les touches");
                toggle("Vibration", "Suit aussi le réglage du téléphone", Prefs.VIBRATE);
                toggle("Son des touches", null, Prefs.SOUND);
                break;
            case CORRECTION:
                title.setText("Correction du texte");
                section("Pendant la frappe");
                toggle("Suggestions", "Proposer des mots au-dessus du clavier", Prefs.SUGGEST);
                toggle("Correction automatique",
                        "Corriger à l'espace ; effacer aussitôt pour annuler", Prefs.AUTOCORRECT);
                if (!getSystemService(TextServicesManager.class).isSpellCheckerEnabled()) {
                    row("Correcteur du téléphone désactivé",
                            "Active le correcteur orthographique dans les réglages Android, "
                            + "rubrique Langues et saisie", null);
                }
                break;
            case THEME:
                title.setText("Thème");
                section("Verre");
                toggle("Verre transparent", "Flou en direct de ce qui est derrière", Prefs.LIVE);
                if (!getSystemService(WindowManager.class).isCrossWindowBlurEnabled()) {
                    row("Flou en direct indisponible",
                            "Désactivé par le téléphone (économie d'énergie ou réglage système)", null);
                }
                slider("Intensité du flou", Prefs.BLUR);
                slider("Opacité du fond transparent", Prefs.OPACITY);
                section("Sans transparence");
                slider("Réfraction du verre", Prefs.REFRACTION);
                toggle("Fond fluide animé", "Utilisé quand aucune image n'est choisie", Prefs.FLUID);
                row("Choisir une image de fond", null, () -> startActivityForResult(
                        new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1));
                slider("Assombrir l'image", Prefs.DIM);
                row("Retirer l'image", null, () -> {
                    Prefs.image(this).delete();
                    refresh();
                });
                break;
            case VOICE:
                title.setText("Saisie vocale");
                row("Micro du clavier", "Ouvre la saisie vocale installée sur le téléphone", null);
                row("Gérer les claviers", "Activer la saisie vocale de Google, par exemple",
                        () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
                break;
            case ABOUT:
                title.setText("À propos");
                row("Clavier Verre", "Version 5.0", null);
                row("Confidentialité", "Pas d'accès à Internet. La correction passe par le correcteur du téléphone, "
                        + "qui reçoit les mots à vérifier", null);
                row("Effet de verre", "Adapté de miuix-glass (Apache 2.0)", null);
                break;
            default:
                title.setText("Paramètres");
                section("Mise en route");
                row("Activer le clavier", "Dans les réglages Android",
                        () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
                row("Choisir Clavier Verre", "Comme clavier actuel",
                        keyboards::showInputMethodPicker);
                section("Clavier");
                row("Préférences", "Touches, saisie, vibration", () -> open(PREFERENCES));
                row("Thème", "Verre, flou, fond", () -> open(THEME));
                row("Correction du texte", "Suggestions, correction automatique",
                        () -> open(CORRECTION));
                row("Saisie vocale", null, () -> open(VOICE));
                row("À propos", null, () -> open(ABOUT));
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        return t;
    }

    private void section(String name) {
        TextView t = text(name, 14, ACCENT);
        t.setPadding(dp(20), dp(20), dp(20), dp(6));
        list.addView(t);
    }

    private LinearLayout labels(String name, String summary) {
        LinearLayout l = column();
        l.addView(text(name, 17, Color.WHITE));
        if (summary != null) l.addView(text(summary, 14, GREY));
        return l;
    }

    private void row(String name, String summary, Runnable action) {
        LinearLayout l = labels(name, summary);
        l.setPadding(dp(20), dp(14), dp(20), dp(14));
        if (action != null) {
            TypedValue ripple = new TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
            l.setBackgroundResource(ripple.resourceId);
            l.setOnClickListener(v -> action.run());
        }
        list.addView(l);
    }

    private void toggle(String name, String summary, String key) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(20), dp(14), dp(20), dp(14));
        line.addView(labels(name, summary),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch s = new Switch(this);
        s.setChecked(Prefs.get(this, key) == 1);
        s.setOnCheckedChangeListener((v, on) -> {
            Prefs.set(this, key, on ? 1 : 0);
            refresh();
        });
        line.addView(s);
        line.setOnClickListener(v -> s.toggle());
        list.addView(line);
    }

    private void slider(String name, String key) {
        LinearLayout l = column();
        l.setPadding(dp(20), dp(12), dp(20), dp(8));
        l.addView(text(name, 17, Color.WHITE));
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(Prefs.get(this, key));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean user) {
                Prefs.set(MainActivity.this, key, value);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { refresh(); }
        });
        l.addView(bar);
        list.addView(l);
    }

    // Relance le clavier s'il est ouvert, pour voir le réglage tout de suite.
    private void refresh() {
        getSystemService(InputMethodManager.class).restartInput(test);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            Files.copy(in, Prefs.image(this).toPath(), StandardCopyOption.REPLACE_EXISTING);
            refresh();
        } catch (IOException e) {
            Toast.makeText(this, "Impossible de lire l'image", Toast.LENGTH_LONG).show();
        }
    }
}
