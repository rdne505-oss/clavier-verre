package fr.rd.clavierverre;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;

import java.io.IOException;

// Fond flouté + touches qui le réfractent comme des lentilles.
final class Glass {
    private static final String LENS =
            "uniform shader bg;"
          + "uniform float2 center;"
          + "uniform float2 halfSize;"
          + "uniform float radius;"
          + "uniform float bevel;"
          + "uniform float strength;"
          + "uniform float4 tint;"
          + "float sdf(float2 p) {"
          + "  float2 q = abs(p) - halfSize + radius;"
          + "  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;"
          + "}"
          + "half4 main(float2 pos) {"
          + "  float2 p = pos - center;"
          + "  float d = sdf(p);"
          + "  float2 n = normalize(float2("
          + "      sdf(p + float2(1.0, 0.0)) - sdf(p - float2(1.0, 0.0)),"
          + "      sdf(p + float2(0.0, 1.0)) - sdf(p - float2(0.0, 1.0))) + 0.00001);"
          + "  float edge = clamp(1.0 + d / bevel, 0.0, 1.0);"
          + "  float2 bend = n * (edge * edge * strength);"
          + "  float3 col = float3("
          + "      bg.eval(pos - bend * 1.12).r,"
          + "      bg.eval(pos - bend).g,"
          + "      bg.eval(pos - bend * 0.88).b);"
          + "  col = mix(col, tint.rgb, tint.a);"
          + "  float rim = smoothstep(0.65, 1.0, edge);"
          + "  float light = max(dot(n, float2(-0.35, -0.94)), 0.0) * 0.42"
          + "              + max(dot(n, float2(0.35, 0.94)), 0.0) * 0.14 + 0.04;"
          + "  col += rim * light;"
          + "  return half4(half3(col), 1.0);"
          + "}";

    private final Context context;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RuntimeShader lens = new RuntimeShader(LENS);
    private final Path panel = new Path();
    private BitmapShader background;
    private String built = "";
    private boolean live;

    Glass(Context context) {
        this.context = context;
        dp = context.getResources().getDisplayMetrics().density;
    }

    void reload() {
        built = "";
        live = Prefs.live(context);
    }

    private void build(int w, int h) {
        int blur = Prefs.get(context, Prefs.BLUR), dim = Prefs.get(context, Prefs.DIM);
        String key = w + "x" + h + ":" + blur + ":" + dim + ":" + Prefs.image(context).lastModified();
        if (key.equals(built)) return;
        built = key;

        int factor = blur == 0 ? 1 : blur < 10 ? 2 : 4;
        int sw = Math.max(1, w / factor), sh = Math.max(1, h / factor);
        Bitmap small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(small);
        c.scale((float) sw / w, (float) sh / h);
        paintScene(c, w, h, dim);
        if (blur > 0) boxBlur(small, Math.max(1, Math.round(blur * 0.8f / factor)));

        background = new BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale((float) w / sw, (float) h / sh);
        background.setLocalMatrix(m);
        background.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
    }

    private void paintScene(Canvas c, int w, int h, int dim) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (Prefs.image(context).exists()) {
            try {
                Bitmap image = ImageDecoder.decodeBitmap(
                        ImageDecoder.createSource(Prefs.image(context)), (decoder, info, source) -> {
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            int side = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                            decoder.setTargetSampleSize(Math.max(1, side / 1600));
                        });
                float scale = Math.max((float) w / image.getWidth(), (float) h / image.getHeight());
                float dw = image.getWidth() * scale, dh = image.getHeight() * scale;
                c.drawBitmap(image, null,
                        new RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), p);
                c.drawColor((dim * 220 / 100) << 24);
                return;
            } catch (IOException ignored) {
                // image illisible : on garde le fond par défaut
            }
        }
        // Graphite, avec quelques lueurs pour que la réfraction ait de quoi travailler.
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF404148, 0xFF1B1C20, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        float[][] glows = {{0.12f, 0.25f, 0.45f}, {0.85f, 0.45f, 0.5f}, {0.4f, 0.8f, 0.55f}};
        int[] colors = {0x555A8CFF, 0x449B6CFF, 0x3340C8FF};
        for (int i = 0; i < glows.length; i++) {
            p.setShader(new RadialGradient(w * glows[i][0], h * glows[i][1], w * glows[i][2],
                    colors[i], colors[i] & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }
    }

    private static void boxBlur(Bitmap bitmap, int radius) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        int[] a = new int[w * h], b = new int[w * h];
        bitmap.getPixels(a, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) {
            blurLines(a, b, w, h, 1, w, radius);
            blurLines(b, a, h, w, w, 1, radius);
        }
        bitmap.setPixels(a, 0, w, 0, 0, w, h);
    }

    private static void blurLines(int[] in, int[] out, int length, int lines,
                                  int step, int lineStep, int radius) {
        int size = radius * 2 + 1;
        for (int line = 0; line < lines; line++) {
            int start = line * lineStep, r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = in[start + Math.max(0, Math.min(length - 1, i)) * step];
                r += (p >> 16) & 255;
                g += (p >> 8) & 255;
                b += p & 255;
            }
            for (int i = 0; i < length; i++) {
                out[start + i * step] = 0xFF000000 | (r / size << 16) | (g / size << 8) | (b / size);
                int add = in[start + Math.min(length - 1, i + radius + 1) * step];
                int drop = in[start + Math.max(0, i - radius) * step];
                r += ((add >> 16) & 255) - ((drop >> 16) & 255);
                g += ((add >> 8) & 255) - ((drop >> 8) & 255);
                b += (add & 255) - (drop & 255);
            }
        }
    }

    void drawPanel(Canvas c, int w, int h) {
        if (!live) build(w, h);
        float corner = 27 * dp;
        RectF r = new RectF(0, 0, w, h + corner);
        panel.reset();
        panel.addRoundRect(r, corner, corner, Path.Direction.CW);
        paint.setStyle(Paint.Style.FILL);
        if (live) {
            // Simple voile graphite : le flou vient de la fenêtre, derrière.
            int alpha = Prefs.get(context, Prefs.OPACITY) * 230 / 100;
            paint.setShader(null);
            paint.setColor((alpha << 24) | 0x222329);
        } else {
            paint.setColor(0xFF000000);
            paint.setShader(background);
        }
        c.drawPath(panel, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * dp);
        paint.setColor(0x66FFFFFF);
        c.drawPath(panel, paint);
    }

    private void drawClearKey(Canvas c, RectF r, float radius, int tint) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(tint);
        c.drawRoundRect(r, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.3f * dp);
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                new int[]{0x99FFFFFF, 0x14FFFFFF, 0x14FFFFFF, 0x44FFFFFF},
                new float[]{0f, 0.3f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
    }

    void drawKey(Canvas c, RectF r, float radius, int tint) {
        if (live) {
            drawClearKey(c, r, radius, tint);
            return;
        }
        lens.setInputShader("bg", background);
        lens.setFloatUniform("center", r.centerX(), r.centerY());
        lens.setFloatUniform("halfSize", r.width() / 2, r.height() / 2);
        lens.setFloatUniform("radius", radius);
        lens.setFloatUniform("bevel", 11 * dp);
        lens.setFloatUniform("strength", Prefs.get(context, Prefs.REFRACTION) * 0.28f * dp);
        lens.setFloatUniform("tint", ((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f,
                (tint & 255) / 255f, (tint >>> 24) / 255f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShader(lens);
        paint.setShadowLayer(3 * dp, 0, 1.5f * dp, 0x66000000);
        c.drawRoundRect(r, radius, radius, paint);
        paint.clearShadowLayer();
        paint.setShader(null);
    }
}
