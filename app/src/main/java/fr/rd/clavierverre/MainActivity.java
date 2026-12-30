package fr.rd.clavierverre;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(60, 200, 60, 60);

        Button enable = new Button(this);
        enable.setText("1. Activer le clavier");
        enable.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        box.addView(enable);

        Button pick = new Button(this);
        pick.setText("2. Choisir Clavier Verre");
        pick.setOnClickListener(v ->
                getSystemService(InputMethodManager.class).showInputMethodPicker());
        box.addView(pick);

        EditText test = new EditText(this);
        test.setHint("3. Essaie ici");
        box.addView(test);
        setContentView(box);
    }
}
