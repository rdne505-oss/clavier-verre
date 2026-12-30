package fr.rd.clavierverre;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

// Icônes au trait, sur une grille de 24 x 24 centrée.
final class Icons {
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    static void draw(Canvas c, String code, float x, float y, float dp, boolean shift, boolean caps, int color) {
        c.save();
        c.translate(x, y);
        c.scale(dp, dp);
        PAINT.setColor(color);
        PAINT.setStrokeWidth(1.8f);
        PAINT.setStrokeCap(Paint.Cap.ROUND);
        PAINT.setStrokeJoin(Paint.Join.ROUND);
        PAINT.setStyle(Paint.Style.STROKE);
        Path p = new Path();
        switch (code) {
            case "SHIFT":
                p.moveTo(0, -10); p.lineTo(10, 0); p.lineTo(5, 0); p.lineTo(5, 8);
                p.lineTo(-5, 8); p.lineTo(-5, 0); p.lineTo(-10, 0); p.close();
                if (shift) PAINT.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(p, PAINT);
                if (caps) c.drawLine(-5, 11.5f, 5, 11.5f, PAINT);
                break;
            case "DEL":
                p.moveTo(-12, 0); p.lineTo(-5, -8); p.lineTo(11, -8); p.lineTo(11, 8);
                p.lineTo(-5, 8); p.close();
                p.moveTo(-1, -3.5f); p.lineTo(6, 3.5f);
                p.moveTo(6, -3.5f); p.lineTo(-1, 3.5f);
                c.drawPath(p, PAINT);
                break;
            case "ENTER":
                p.moveTo(9, -6); p.lineTo(9, 2); p.lineTo(-9, 2);
                p.moveTo(-4, -3); p.lineTo(-9, 2); p.lineTo(-4, 7);
                c.drawPath(p, PAINT);
                break;
            case "EMOJI":
                c.drawCircle(0, 0, 10, PAINT);
                c.drawArc(-5, -5, 5, 5.5f, 25, 130, false, PAINT);
                PAINT.setStyle(Paint.Style.FILL);
                c.drawCircle(-3.5f, -2.5f, 1.4f, PAINT);
                c.drawCircle(3.5f, -2.5f, 1.4f, PAINT);
                break;
            case "TOOLS":
                PAINT.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 4; i++) {
                    float left = i % 2 == 0 ? -8 : 1, top = i < 2 ? -8 : 1;
                    c.drawRoundRect(left, top, left + 7, top + 7, 2, 2, PAINT);
                }
                break;
            case "MIC":
                c.drawArc(-7, -6, 7, 6, 0, 180, false, PAINT);
                c.drawLine(0, 6, 0, 10, PAINT);
                PAINT.setStyle(Paint.Style.FILL);
                c.drawRoundRect(-3.5f, -10, 3.5f, 2, 3.5f, 3.5f, PAINT);
                break;
        }
        c.restore();
    }
}
