package fr.rd.clavierverre;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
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

public class MainActivity extends Activity {
    private LinearLayout box;
    private EditText test;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(60, 60, 60, 60);

        button("1. Activer le clavier",
                () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button("2. Choisir Clavier Verre",
                () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        test = new EditText(this);
        test.setHint("3. Essaie ici");
        box.addView(test);

        Switch live = new Switch(this);
        live.setText("Verre transparent (flou en direct)");
        live.setChecked(Prefs.get(this, Prefs.LIVE) == 1);
        live.setOnCheckedChangeListener((v, on) -> {
            Prefs.set(this, Prefs.LIVE, on ? 1 : 0);
            refresh();
        });
        box.addView(live);
        if (!getSystemService(WindowManager.class).isCrossWindowBlurEnabled()) {
            TextView warning = new TextView(this);
            warning.setText("Le flou en direct est désactivé sur ce téléphone pour le moment "
                    + "(économie d'énergie ou réglage système).");
            box.addView(warning);
        }
        toggle("Rangée de chiffres", Prefs.NUMBERS);
        toggle("Fond fluide animé (mode non transparent, sans image)", Prefs.FLUID);
        slider("Intensité du flou", Prefs.BLUR);
        slider("Opacité du fond (mode transparent)", Prefs.OPACITY);
        slider("Réfraction du verre (mode non transparent)", Prefs.REFRACTION);
        slider("Assombrir l'image (mode non transparent)", Prefs.DIM);
        button("Choisir une image (mode non transparent)", () -> startActivityForResult(
                new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1));
        button("Retirer l'image", () -> {
            Prefs.image(this).delete();
            refresh();
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }

    private void toggle(String label, String key) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setPadding(0, 30, 0, 0);
        s.setChecked(Prefs.get(this, key) == 1);
        s.setOnCheckedChangeListener((v, on) -> {
            Prefs.set(this, key, on ? 1 : 0);
            refresh();
        });
        box.addView(s);
    }

    private void slider(String label, String key) {
        TextView title = new TextView(this);
        title.setText(label);
        title.setPadding(0, 40, 0, 10);
        box.addView(title);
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
        box.addView(bar);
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
