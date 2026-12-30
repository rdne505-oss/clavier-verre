package fr.rd.clavierverre;

import android.graphics.Canvas;
import android.media.AudioManager;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;

import java.util.ArrayList;
import java.util.List;

class KeyboardView extends View {
    private static final String SHIFT = "SHIFT", DEL = "DEL", SYM = "SYM", SYM2 = "SYM2",
            ABC = "ABC", EMOJI = "EMOJI", SPACE = "SPACE", ENTER = "ENTER",
            PASTE = "PASTE", LEFT = "LEFT", RIGHT = "RIGHT", HIDE = "HIDE",
            TOOLS = "TOOLS", MIC = "MIC", SETTINGS = "SETTINGS";

    private static final String[][] LETTERS = {
            {"a", "z", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"q", "s", "d", "f", "g", "h", "j", "k", "l", "m"},
            {SHIFT, "w", "x", "c", "v", "b", "n", "'", DEL},
            {SYM, EMOJI, SPACE, ".", ENTER}};
    private static final String[][] LETTERS_NUM = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            LETTERS[0], LETTERS[1], LETTERS[2], LETTERS[3]};
    private static final String[][] SYMBOLS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"@", "#", "€", "_", "&", "-", "+", "(", ")", "/"},
            {SYM2, "*", "\"", "'", ":", ";", "!", "?", DEL},
            {ABC, ",", EMOJI, SPACE, ".", ENTER}};
    private static final String[][] SYMBOLS2 = {
            {"~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆"},
            {"£", "$", "¥", "^", "°", "=", "{", "}", "[", "]"},
            {SYM, "\\", "%", "©", "®", "™", "<", ">", DEL},
            {ABC, ",", EMOJI, SPACE, ".", ENTER}};
    private static final String[][] EMOJIS = {
            {"😀", "😂", "🤣", "😊", "😍", "🥰", "😘", "😎"},
            {"😅", "😭", "😡", "🥺", "😴", "🤔", "🙄", "😱"},
            {"👍", "👎", "👏", "🙏", "💪", "👀", "🔥", "✨"},
            {ABC, "❤️", "💜", "💙", "🎉", "💀", "🌸", DEL}};

    private static final String[][] PANEL = {
            {PASTE, LEFT, RIGHT},
            {SETTINGS, HIDE},
            {ABC}};
    private static final String HINT_KEYS = "azertyuiopqsdfghjklmwxcvbn'";

    private static final class Key {
        final String code;
        final RectF r;
        float grow, speed;
        Key(String code, RectF r) { this.code = code; this.r = r; }
    }

    private final KeyboardService service;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Key> keys = new ArrayList<>();
    private final float dp;
    private String[][] page = LETTERS;
    private boolean shift, caps, longUsed, cursorMode;
    private long lastShift;
    private int imeOptions, bottomInset, pointer = -1, choice;
    private Key pressed;
    private String[] alternates;
    private float startX;
    private final Glass glass;
    private static final String SUGGESTION = "SUG:";
    private List<String> suggestions = new ArrayList<>();
    private float touchX, touchY;

    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            longUsed = true;
            service.delete();
            handler.postDelayed(this, 55);
        }
    };
    private final Runnable longPress = () -> {
        if (pressed == null) return;
        alternates = alternatesFor(pressed.code);
        if (alternates != null) {
            choice = 0;
            longUsed = true;
            buzz(HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        }
    };

    KeyboardView(KeyboardService service) {
        super(service);
        this.service = service;
        dp = getResources().getDisplayMetrics().density;
        glass = new Glass(service);
        setOnApplyWindowInsetsListener((v, insets) -> {
            bottomInset = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            requestLayout();
            return insets;
        });
    }

    void reset(boolean numeric, int options) {
        cancelPress();
        page = numeric ? SYMBOLS : letters();
        imeOptions = options;
        caps = false;
        glass.reload();
        layoutKeys();
    }

    private String[][] letters() {
        return Prefs.get(getContext(), Prefs.NUMBERS) == 1 ? LETTERS_NUM : LETTERS;
    }

    private boolean isLetters() {
        return page == LETTERS || page == LETTERS_NUM;
    }

    // Hauteur des touches : de 85 % à 115 %.
    private float scale() {
        return 0.85f + Prefs.get(getContext(), Prefs.HEIGHT) * 0.003f;
    }

    private void buzz(int kind) {
        if (Prefs.get(getContext(), Prefs.VIBRATE) == 1) performHapticFeedback(kind);
        if (kind == HapticFeedbackConstants.KEYBOARD_TAP
                && Prefs.get(getContext(), Prefs.SOUND) == 1) {
            getContext().getSystemService(AudioManager.class)
                    .playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f);
        }
    }

    private float extraHeight() {
        return Prefs.get(getContext(), Prefs.NUMBERS) == 1 ? 50 * dp * scale() : 0;
    }

    void setSuggestions(List<String> words) {
        if (words.equals(suggestions)) return;
        suggestions = new ArrayList<>(words);
        layoutSuggestions();
        invalidate();
    }

    private void layoutSuggestions() {
        keys.removeIf(k -> k.code.startsWith(SUGGESTION));
        if (suggestions.isEmpty() || getWidth() == 0) return;
        float left = 50 * dp, width = (getWidth() - 2 * left) / suggestions.size();
        for (int i = 0; i < suggestions.size(); i++) {
            keys.add(new Key(SUGGESTION + suggestions.get(i), new RectF(left + i * width + 3 * dp,
                    9 * dp, left + (i + 1) * width - 3 * dp, 41 * dp)));
        }
    }

    void setAutoShift(boolean on) {
        if (!caps) { shift = on; invalidate(); }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) (52 * dp + 232 * dp * scale() + extraHeight() + Math.max(80 * dp, bottomInset + 40 * dp)));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        layoutKeys();
    }

    private void layoutKeys() {
        keys.clear();
        float w = getWidth(), bar = 52 * dp, row = 58 * dp * scale(), gx = 3 * dp, gy = 5.5f * dp;
        float side = 2.5f * dp;
        if (w == 0) return;
        keys.add(new Key(TOOLS, new RectF(8 * dp, 8 * dp, 42 * dp, 42 * dp)));
        keys.add(new Key(MIC, new RectF(w - 42 * dp, 8 * dp, w - 8 * dp, 42 * dp)));
        // La hauteur reste la même sur toutes les pages.
        float top = bar, height = (4 * row + extraHeight()) / page.length;
        for (int y = 0; y < page.length; y++) {
            float h = page == LETTERS_NUM ? (y == 0 ? 50 * dp * scale() : row) : height;
            float total = 0;
            for (String c : page[y]) total += weight(c);
            float min = page == EMOJIS ? 8 : page == PANEL ? 3 : 10;
            float unit = (w - 2 * side) / Math.max(total, min);
            float x = (w - total * unit) / 2;
            for (String c : page[y]) {
                float width = weight(c) * unit;
                keys.add(new Key(c, new RectF(x + gx, top + gy, x + width - gx, top + h - gy)));
                x += width;
            }
            top += h;
        }
        layoutSuggestions();
        invalidate();
    }

    private float weight(String c) {
        if (page == EMOJIS || page == PANEL) return 1;
        if (c.equals(SPACE)) return isLetters() ? 5.1f : 4;
        if (c.equals(SHIFT) || c.equals(DEL) || c.equals(SYM2)) return 1.5f;
        if (c.equals(SYM) && page == SYMBOLS2) return 1.5f;
        if (c.equals(SYM) || c.equals(ABC) || c.equals(ENTER)) return isLetters() ? 1.5f : 1.7f;
        if (c.equals(EMOJI) || c.equals(",") || c.equals(".")) return isLetters() ? .95f : 1.1f;
        return 1;
    }

    private String[] alternatesFor(String code) {
        String list;
        switch (code) {
            case "a": list = "1 à â æ"; break;
            case "z": list = "2"; break;
            case "e": list = "3 é è ê ë"; break;
            case "r": list = "4"; break;
            case "t": list = "5"; break;
            case "y": list = "6 ÿ"; break;
            case "u": list = "7 ù û ü"; break;
            case "i": list = "8 î ï"; break;
            case "o": list = "9 ô ö œ"; break;
            case "p": list = "0"; break;
            case "q": list = "@"; break;
            case "s": list = "#"; break;
            case "d": list = "€"; break;
            case "f": list = "_"; break;
            case "g": list = "&"; break;
            case "h": list = "-"; break;
            case "j": list = "+"; break;
            case "k": list = "("; break;
            case "l": list = ")"; break;
            case "m": list = "/"; break;
            case "w": list = "*"; break;
            case "x": list = "\""; break;
            case "c": list = "' ç"; break;
            case "v": list = ":"; break;
            case "b": list = ";"; break;
            case "n": list = "! ñ"; break;
            case "'": list = "?"; break;
            case ".": list = ", ? ! … : ;"; break;
            default: return null;
        }
        // Avec la rangée de chiffres, l'appui long donne directement l'accent.
        if (page == LETTERS_NUM && !list.isEmpty() && Character.isDigit(list.charAt(0))) {
            list = list.substring(1).trim();
            if (list.isEmpty()) return null;
        }
        String[] out = list.split(" ");
        if (shift) for (int i = 0; i < out.length; i++) out[i] = out[i].toUpperCase();
        return out;
    }

    private void text(Canvas c, String s, float x, float y, float size, int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size * dp);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private String label(String code) {
        switch (code) {
            case SYM: return "?123";
            case SYM2: return "=\\<";
            case ABC: return "ABC";
            case SPACE: return "";
            case PASTE: return "Coller";
            case LEFT: return "◂";
            case RIGHT: return "▸";
            case HIDE: return "Fermer";
            case SETTINGS: return "Réglages";
            default: return shift && isLetters() ? code.toUpperCase() : code;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        glass.drawPanel(c, getWidth(), getHeight());
        boolean moving = false;
        for (Key k : keys) {
            boolean down = k == pressed;
            // Ressort : la touche gonfle sous le doigt puis rebondit comme une goutte.
            float target = down ? 1 : 0;
            k.speed = (k.speed + (target - k.grow) * 0.28f) * 0.68f;
            k.grow += k.speed;
            if (Math.abs(k.speed) > 0.002f || Math.abs(target - k.grow) > 0.002f) moving = true;
            else k.grow = target;

            boolean round = k.code.equals(TOOLS) || k.code.equals(MIC);
            boolean accent = k.code.equals(ENTER) || (k.code.equals(SHIFT) && (shift || caps));
            boolean pill = round || k.code.equals(SPACE) || k.code.equals(ENTER);
            float radius = pill ? k.r.height() / 2 : Math.min(16 * dp, k.r.width() * 0.46f);
            // Comme les tuiles d'HyperOS : verre gris au repos, blanc plein quand c'est actif.
            int base = accent ? 0xE8F2F2F4 : 0x1CFFFFFF;
            int alpha = Math.max(0, Math.min(255, (base >>> 24) + (int) (60 * k.grow)));
            RectF r = new RectF(k.r);
            float swell = (k.code.equals(SPACE) ? 2 : 4) * dp * k.grow;
            r.inset(-swell, -swell * 1.25f);
            glass.drawKey(c, r, radius + swell, (alpha << 24) | (base & 0xFFFFFF));
            if (down) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF000000);
                paint.setShader(new RadialGradient(touchX, touchY, 46 * dp,
                        0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, radius + swell, radius + swell, paint);
                paint.setShader(null);
            }
            drawLabel(c, k);
        }
        if (moving || glass.animated()) postInvalidateOnAnimation();
        if (pressed != null && alternates != null) {
            RectF box = popupBounds();
            glass.drawKey(c, box, 14 * dp, 0xAA55576A);
            float cell = box.width() / alternates.length;
            for (int i = 0; i < alternates.length; i++) {
                float cx = box.left + cell * (i + 0.5f);
                if (i == choice) {
                    paint.setShader(null);
                    paint.setColor(0x66FFFFFF);
                    c.drawCircle(cx, box.centerY(), 18 * dp, paint);
                }
                text(c, alternates[i], cx, box.centerY(), 22, 0xFFFFFFFF);
            }
        }
    }

    private void drawLabel(Canvas c, Key k) {
        float x = k.r.centerX(), y = k.r.centerY();
        if (k.code.startsWith(SUGGESTION)) {
            String word = k.code.substring(SUGGESTION.length());
            paint.setTextSize(16 * dp);
            float size = 16 * Math.min(1, (k.r.width() - 10 * dp) / paint.measureText(word));
            text(c, word, x, y, size, 0xFFFFFFFF);
            return;
        }
        switch (k.code) {
            case TOOLS:
            case MIC:
            case SHIFT:
            case DEL:
            case EMOJI:
            case ENTER:
                int action = imeOptions & EditorInfo.IME_MASK_ACTION;
                if (k.code.equals(ENTER) && action == EditorInfo.IME_ACTION_SEARCH) {
                    text(c, "🔍", x, y, 20, 0xFF4A7CF5);
                } else if (k.code.equals(ENTER) && action == EditorInfo.IME_ACTION_SEND) {
                    text(c, "➤", x, y, 22, 0xFF4A7CF5);
                } else {
                    boolean lit = k.code.equals(ENTER) || (k.code.equals(SHIFT) && (shift || caps));
                    Icons.draw(c, k.code, x, y, dp, shift || caps, caps,
                            lit ? 0xFF4A7CF5 : 0xFFFFFFFF);
                }
                return;
            default:
                String s = label(k.code);
                text(c, s, x, y, s.length() > 2 ? 15 : 22, 0xFFFFFFFF);
                if (isLetters() && k.code.length() == 1 && HINT_KEYS.contains(k.code)) {
                    String[] alt = alternatesFor(k.code);
                    if (alt != null) {
                        text(c, alt[0], k.r.right - 7 * dp, k.r.top + 9 * dp, 10, 0xCCFFFFFF);
                    }
                }
        }
    }

    private RectF popupBounds() {
        float width = alternates.length * 40 * dp;
        float left = Math.max(4 * dp, Math.min(pressed.r.left, getWidth() - width - 4 * dp));
        float top = Math.max(0, pressed.r.top - 52 * dp);
        return new RectF(left, top, left + width, top + 48 * dp);
    }

    private Key find(float x, float y) {
        Key best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Key k : keys) {
            float dx = Math.max(0, Math.max(k.r.left - x, x - k.r.right));
            float dy = Math.max(0, Math.max(k.r.top - y, y - k.r.bottom));
            float d = dx * dx + dy * dy;
            if (d < bestDistance) { best = k; bestDistance = d; }
        }
        return best;
    }

    private void press(float x, float y, int id) {
        pointer = id;
        pressed = find(x, y);
        touchX = x;
        touchY = y;
        startX = x;
        longUsed = cursorMode = false;
        if (pressed == null) return;
        buzz(HapticFeedbackConstants.KEYBOARD_TAP);
        if (pressed.code.equals(DEL)) {
            service.delete();
            handler.postDelayed(repeat, 380);
        } else {
            handler.postDelayed(longPress, 200 + Prefs.get(getContext(), Prefs.DELAY) * 4);
        }
        invalidate();
    }

    private void release() {
        if (pressed == null) return;
        String code = pressed.code;
        if (alternates != null) {
            service.type(alternates[choice]);
            if (!caps) shift = false;
        } else if (!longUsed && !cursorMode && !code.equals(DEL)) {
            activate(code);
        }
        cancelPress();
    }

    private void cancelPress() {
        handler.removeCallbacks(repeat);
        handler.removeCallbacks(longPress);
        pressed = null;
        alternates = null;
        pointer = -1;
        invalidate();
    }

    private void activate(String code) {
        if (code.startsWith(SUGGESTION)) {
            service.pick(code.substring(SUGGESTION.length()));
            return;
        }
        switch (code) {
            case SHIFT:
                long now = System.currentTimeMillis();
                if (caps) { caps = shift = false; }
                else if (now - lastShift < 350) { caps = shift = true; }
                else shift = !shift;
                lastShift = now;
                break;
            case SYM: show(SYMBOLS); break;
            case SYM2: show(SYMBOLS2); break;
            case ABC: show(letters()); break;
            case EMOJI: show(page == EMOJIS ? letters() : EMOJIS); break;
            case SPACE: service.space(); break;
            case TOOLS: show(page == PANEL ? letters() : PANEL); break;
            case MIC: service.voice(); break;
            case SETTINGS: service.openSettings(); break;
            case ENTER: service.enter(); break;
            case PASTE: service.paste(); break;
            case LEFT: service.moveCursor(false); break;
            case RIGHT: service.moveCursor(true); break;
            case HIDE: service.requestHideSelf(0); break;
            default:
                String s = label(code);
                if (!caps) shift = false;
                service.type(s);
        }
    }

    private void show(String[][] next) {
        page = next;
        layoutKeys();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), i = e.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            release();
            press(e.getX(i), e.getY(i), e.getPointerId(i));
        } else if (action == MotionEvent.ACTION_MOVE && pressed != null) {
            int p = e.findPointerIndex(pointer);
            if (p < 0) return true;
            float x = e.getX(p);
            touchX = x;
            touchY = e.getY(p);
            invalidate();
            if (alternates != null) {
                RectF box = popupBounds();
                choice = Math.max(0, Math.min(alternates.length - 1,
                        (int) ((x - box.left) / (box.width() / alternates.length))));
                invalidate();
            } else if (pressed.code.equals(SPACE)
                    && Math.abs(x - startX) > (cursorMode ? 12 : 24) * dp) {
                // Glisser sur la barre d'espace déplace le curseur, comme sur Gboard.
                handler.removeCallbacks(longPress);
                cursorMode = true;
                service.moveCursor(x > startX);
                startX = x;
            }
        } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP)
                && e.getPointerId(i) == pointer) {
            release();
        } else if (action == MotionEvent.ACTION_CANCEL) {
            cancelPress();
        }
        return true;
    }
}
