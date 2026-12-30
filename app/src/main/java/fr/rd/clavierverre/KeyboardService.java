package fr.rd.clavierverre;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Toast;

public class KeyboardService extends InputMethodService {
    private KeyboardView keyboard;
    private long lastSpace;
    private Corrector corrector;

    @Override
    public void onCreate() {
        setTheme(R.style.Clavier);
        super.onCreate();
        corrector = new Corrector(this, words -> {
            if (keyboard != null) keyboard.setSuggestions(words);
        });
    }

    @Override
    public void onDestroy() {
        corrector.close();
        super.onDestroy();
    }

    void pick(String word) {
        corrector.pick(word);
    }

    @Override
    public View onCreateInputView() {
        keyboard = new KeyboardView(this);
        return keyboard;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        Window w = getWindow().getWindow();
        if (w != null) {
            boolean live = Prefs.live(this);
            float corner = 27 * getResources().getDisplayMetrics().density;
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(Color.TRANSPARENT);
            shape.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
            w.setFormat(PixelFormat.TRANSLUCENT);
            w.setBackgroundDrawable(shape);
            w.setNavigationBarColor(Color.TRANSPARENT);
            w.setNavigationBarContrastEnforced(false);
            w.setBackgroundBlurRadius(live ? Prefs.get(this, Prefs.BLUR) * 3 / 2 : 0);
        }
        int type = info.inputType & InputType.TYPE_MASK_CLASS;
        boolean numeric = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE;
        keyboard.reset(numeric, info.imeOptions);
        keyboard.requestLayout();
        keyboard.invalidate();
        updateCaps();
    }

    @Override
    public void onUpdateSelection(int a, int b, int c, int d, int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        updateCaps();
        corrector.update();
    }

    private void updateCaps() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo info = getCurrentInputEditorInfo();
        if (ic == null || info == null || keyboard == null) return;
        keyboard.setAutoShift(Prefs.get(this, Prefs.AUTOCAPS) == 1
                && ic.getCursorCapsMode(info.inputType) != 0);
    }

    void type(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (text.length() == 1 && ".,!?;:".contains(text)) corrector.correct(text);
        ic.commitText(text, 1);
    }

    void space() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        corrector.correct(" ");
        long now = System.currentTimeMillis();
        CharSequence before = ic.getTextBeforeCursor(2, 0);
        if (Prefs.get(this, Prefs.DOUBLESPACE) == 1 && now - lastSpace < 400 && before != null && before.length() == 2
                && before.charAt(1) == ' ' && Character.isLetterOrDigit(before.charAt(0))) {
            ic.deleteSurroundingText(1, 0);
            ic.commitText(". ", 1);
            lastSpace = 0;
        } else {
            ic.commitText(" ", 1);
            lastSpace = now;
        }
    }

    void delete() {
        if (!corrector.undo()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
    }

    void moveCursor(boolean right) {
        sendDownUpKeyEvents(right ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT);
    }

    void enter() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo info = getCurrentInputEditorInfo();
        if (ic == null || info == null) return;
        int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean noAction = (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        if (!noAction && action != EditorInfo.IME_ACTION_NONE
                && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action);
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        }
    }

    void voice() {
        InputMethodManager manager = getSystemService(InputMethodManager.class);
        for (InputMethodInfo ime : manager.getEnabledInputMethodList()) {
            for (InputMethodSubtype subtype : manager.getEnabledInputMethodSubtypeList(ime, true)) {
                if ("voice".equals(subtype.getMode())) {
                    switchInputMethod(ime.getId(), subtype);
                    return;
                }
            }
        }
        Toast.makeText(this, "Aucune saisie vocale activée", Toast.LENGTH_SHORT).show();
    }

    void openSettings() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    void paste() {
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
            CharSequence text = clip.getItemAt(0).coerceToText(this);
            if (text != null) type(text.toString());
        }
    }
}
