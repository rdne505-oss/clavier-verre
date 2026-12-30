package fr.rd.clavierverre;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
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
            PASTE = "PASTE", LEFT = "LEFT", RIGHT = "RIGHT", HIDE = "HIDE";

    private static final String[][] LETTERS = {
            {"a", "z", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"q", "s", "d", "f", "g", "h", "j", "k", "l", "m"},
            {SHIFT, "w", "x", "c", "v", "b", "n", "'", DEL},
            {SYM, ",", EMOJI, SPACE, ".", ENTER}};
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

    private static final class Key {
        final String code;
        final RectF r;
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
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        }
    };

    KeyboardView(KeyboardService service) {
        super(service);
        this.service = service;
        dp = getResources().getDisplayMetrics().density;
        setOnApplyWindowInsetsListener((v, insets) -> {
            bottomInset = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            requestLayout();
            return insets;
        });
    }

    void reset(boolean numeric, int options) {
        cancelPress();
        page = numeric ? SYMBOLS : LETTERS;
        imeOptions = options;
        caps = false;
        layoutKeys();
    }

    void setAutoShift(boolean on) {
        if (!caps) { shift = on; invalidate(); }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) (282 * dp) + bottomInset);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        layoutKeys();
    }

    private void layoutKeys() {
        keys.clear();
        float w = getWidth(), bar = 46 * dp, row = 57 * dp, gap = 3 * dp;
        if (w == 0) return;
        String[] tools = {EMOJI, PASTE, LEFT, RIGHT, HIDE};
        for (int i = 0; i < tools.length; i++) {
            keys.add(new Key(tools[i], new RectF(i * w / 5 + 10 * dp, 6 * dp,
                    (i + 1) * w / 5 - 10 * dp, bar - 4 * dp)));
        }
        for (int y = 0; y < page.length; y++) {
            float total = 0;
            for (String c : page[y]) total += weight(c);
            float unit = w / Math.max(total, page == EMOJIS ? 8 : 10);
            float x = (w - total * unit) / 2;
            for (String c : page[y]) {
                float width = weight(c) * unit;
                keys.add(new Key(c, new RectF(x + gap, bar + y * row + gap,
                        x + width - gap, bar + (y + 1) * row - gap)));
                x += width;
            }
        }
        invalidate();
    }

    private float weight(String c) {
        if (page == EMOJIS) return 1;
        if (c.equals(SPACE)) return 4;
        if (c.equals(SHIFT) || c.equals(DEL) || c.equals(SYM2)) return 1.5f;
        if (c.equals(SYM) || c.equals(ABC)) return page == SYMBOLS2 && c.equals(SYM) ? 1.5f : 1.7f;
        if (c.equals(ENTER)) return 1.7f;
        if (c.equals(EMOJI) || c.equals(",") || c.equals(".")) return 1.1f;
        return 1;
    }

    private String[] alternatesFor(String code) {
        String list;
        switch (code) {
            case "a": list = "à â æ 1"; break;
            case "z": list = "2"; break;
            case "e": list = "é è ê ë 3"; break;
            case "r": list = "4"; break;
            case "t": list = "5"; break;
            case "y": list = "ÿ 6"; break;
            case "u": list = "ù û ü 7"; break;
            case "i": list = "î ï 8"; break;
            case "o": list = "ô ö œ 9"; break;
            case "p": list = "0"; break;
            case "c": list = "ç"; break;
            case "n": list = "ñ"; break;
            case ".": list = "? ! … : ;"; break;
            default: return null;
        }
        String[] out = list.split(" ");
        if (shift) for (int i = 0; i < out.length; i++) out[i] = out[i].toUpperCase();
        return out;
    }

    // Plaque de verre : voile translucide, reflet en haut, liseré lumineux.
    private void glass(Canvas c, RectF r, float radius, int top, int bottom) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShadowLayer(5 * dp, 0, 2 * dp, 0x55100838);
        paint.setShader(new LinearGradient(0, r.top, 0, r.bottom, top, bottom, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, paint);
        paint.clearShadowLayer();
        paint.setShader(new LinearGradient(0, r.top, 0, r.centerY(), 0x40FFFFFF, 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawRoundRect(r.left + 2 * dp, r.top + dp, r.right - 2 * dp, r.centerY(),
                radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * dp);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{0xCCFFFFFF, 0x18FFFFFF, 0x18FFFFFF, 0x88A8E8FF},
                new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
    }

    private void text(Canvas c, String s, float x, float y, float size, int color) {
        paint.setShader(null);
        paint.setColor(color);
        paint.setTextSize(size * dp);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private String label(String code) {
        switch (code) {
            case SHIFT: return caps ? "⇪" : "⇧";
            case DEL: return "⌫";
            case SYM: return "?123";
            case SYM2: return "=\\<";
            case ABC: return "ABC";
            case EMOJI: return "☺";
            case SPACE: return "Français";
            case PASTE: return "Coller";
            case LEFT: return "◀";
            case RIGHT: return "▶";
            case HIDE: return "▼";
            case ENTER:
                int a = imeOptions & EditorInfo.IME_MASK_ACTION;
                if (a == EditorInfo.IME_ACTION_SEARCH) return "🔍";
                if (a == EditorInfo.IME_ACTION_SEND) return "➤";
                if (a == EditorInfo.IME_ACTION_DONE) return "✓";
                return "↵";
            default: return shift && page == LETTERS ? code.toUpperCase() : code;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xD91B2A6B, 0xD94B2A8F, 0xD9221650}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * 0.15f, h * 0.2f, w * 0.6f,
                0x8830C8FF, 0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * 0.9f, h * 0.8f, w * 0.7f,
                0x88FF5FD2, 0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);

        for (Key k : keys) {
            boolean down = k == pressed;
            boolean accent = k.code.equals(ENTER) || (k.code.equals(SHIFT) && (shift || caps));
            float radius = k.code.equals(SPACE) || k.code.equals(ENTER) ? k.r.height() / 2 : 13 * dp;
            if (accent) glass(c, k.r, radius, 0xDD7FD4FF, 0xCC8B6CFF);
            else if (down) glass(c, k.r, radius, 0x99FFFFFF, 0x66B9A6FF);
            else glass(c, k.r, radius, 0x3DFFFFFF, 0x1FFFFFFF);
            String s = label(k.code);
            float size = s.length() > 2 ? 14 : 22;
            text(c, s, k.r.centerX(), k.r.centerY(), size, 0xFFFFFFFF);
            String[] alt = page == LETTERS && k.code.matches("[azertyuiop]")
                    ? alternatesFor(k.code) : null;
            if (alt != null) {
                text(c, alt[alt.length - 1], k.r.right - 8 * dp, k.r.top + 9 * dp, 9, 0xBBFFFFFF);
            }
        }
        if (pressed != null && alternates != null) {
            RectF box = popupBounds();
            glass(c, box, 16 * dp, 0xF27A63E8, 0xF24A36B0);
            float cell = box.width() / alternates.length;
            for (int i = 0; i < alternates.length; i++) {
                float cx = box.left + cell * (i + 0.5f);
                if (i == choice) {
                    paint.setColor(0x77FFFFFF);
                    c.drawCircle(cx, box.centerY(), 18 * dp, paint);
                }
                text(c, alternates[i], cx, box.centerY(), 22, 0xFFFFFFFF);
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
        startX = x;
        longUsed = cursorMode = false;
        if (pressed == null) return;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (pressed.code.equals(DEL)) {
            service.delete();
            handler.postDelayed(repeat, 380);
        } else {
            handler.postDelayed(longPress, 320);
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
            case ABC: show(LETTERS); break;
            case EMOJI: show(page == EMOJIS ? LETTERS : EMOJIS); break;
            case SPACE: service.space(); break;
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
