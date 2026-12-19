package com.cj.pengingatsholat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Elemen visual programatis (tanpa aset gambar): ikon vektor garis,
 * header gradasi dengan siluet kubah, cincin hitung mundur, dan
 * ilustrasi keadaan kosong.
 */
public class Ui {

    /** Ikon garis sederhana digambar dengan Canvas. */
    public static class IconView extends View {
        public static final int HOME = 0, BELL = 1, MAIL = 2, CALENDAR = 3,
                GEAR = 4, PLUS = 5, MIC = 6, SEND = 7, PLAY = 8, CHECK = 9,
                MOON = 10, CLOCK = 11, SPARK = 12, EDIT = 13, TRASH = 14,
                SOUND = 15, SERVER = 16, SUN = 17, REFRESH = 18,
                EYE = 19, EYE_OFF = 20, LOCK = 21, CHEVRON = 22, BACK = 23, PIN = 24, BELL_RING = 25;
        private int kind;
        private int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public IconView(Context c, int kind, int color) {
            super(c);
            this.kind = kind;
            this.color = color;
        }

        public void setColor(int color) {
            this.color = color;
            invalidate();
        }

        public void setKind(int kind) {
            this.kind = kind;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 24f;
            cv.save();
            cv.translate((w - 24 * s) / 2f, (h - 24 * s) / 2f);
            cv.scale(s, s);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.9f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            switch (kind) {
                case HOME:
                    path(cv, new float[]{4, 11, 12, 4, 20, 11});
                    path(cv, new float[]{6, 9.5f, 6, 20, 18, 20, 18, 9.5f});
                    path(cv, new float[]{10, 20, 10, 14, 14, 14, 14, 20});
                    break;
                case BELL:
                    cv.drawArc(new RectF(6, 4, 18, 18), 180, 180, false, p);
                    path(cv, new float[]{6, 13, 6, 17, 18, 17, 18, 13});
                    cv.drawLine(4.5f, 17, 19.5f, 17, p);
                    cv.drawArc(new RectF(10, 18, 14, 21.5f), 0, 180, false, p);
                    cv.drawCircle(12, 3.6f, 0.9f, fill());
                    break;
                case MAIL:
                    cv.drawRoundRect(new RectF(3.5f, 6, 20.5f, 18), 2, 2, p);
                    path(cv, new float[]{4, 7.5f, 12, 13, 20, 7.5f});
                    break;
                case CALENDAR:
                    cv.drawRoundRect(new RectF(4, 5.5f, 20, 20), 2, 2, p);
                    cv.drawLine(4, 10, 20, 10, p);
                    cv.drawLine(8, 3.5f, 8, 7.5f, p);
                    cv.drawLine(16, 3.5f, 16, 7.5f, p);
                    cv.drawCircle(8.5f, 14, 1.1f, fill());
                    cv.drawCircle(12, 14, 1.1f, fill());
                    cv.drawCircle(15.5f, 14, 1.1f, fill());
                    break;
                case GEAR:
                    cv.drawCircle(12, 12, 3.4f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        float x1 = 12 + (float) Math.cos(a) * 6.2f;
                        float y1 = 12 + (float) Math.sin(a) * 6.2f;
                        float x2 = 12 + (float) Math.cos(a) * 8.6f;
                        float y2 = 12 + (float) Math.sin(a) * 8.6f;
                        cv.drawLine(x1, y1, x2, y2, p);
                    }
                    break;
                case PLUS:
                    cv.drawLine(12, 5, 12, 19, p);
                    cv.drawLine(5, 12, 19, 12, p);
                    break;
                case MIC:
                    cv.drawRoundRect(new RectF(9.5f, 3.5f, 14.5f, 14), 2.5f, 2.5f, p);
                    cv.drawArc(new RectF(6, 8, 18, 18), 0, 180, false, p);
                    cv.drawLine(12, 18, 12, 21, p);
                    cv.drawLine(8.5f, 21, 15.5f, 21, p);
                    break;
                case SEND:
                    path(cv, new float[]{4, 12, 20, 4.5f, 14.5f, 20, 11, 14, 4, 12});
                    cv.drawLine(11, 14, 20, 4.5f, p);
                    break;
                case PLAY: {
                    Path t = new Path();
                    t.moveTo(8, 5.5f); t.lineTo(19, 12); t.lineTo(8, 18.5f); t.close();
                    cv.drawPath(t, fill());
                    break;
                }
                case CHECK:
                    path(cv, new float[]{5, 12.5f, 10, 17.5f, 19, 7});
                    break;
                case MOON: {
                    Path t = new Path();
                    t.addArc(new RectF(5, 4, 19, 20), 110, 290);
                    t.addArc(new RectF(9.5f, 5.5f, 20.5f, 18.5f), 250, -260);
                    cv.drawPath(t, p);
                    break;
                }
                case CLOCK:
                    cv.drawCircle(12, 12, 8.2f, p);
                    path(cv, new float[]{12, 7.5f, 12, 12, 15.5f, 14});
                    break;
                case SPARK:
                    path(cv, new float[]{12, 3.5f, 13.8f, 10.2f, 20.5f, 12, 13.8f, 13.8f,
                            12, 20.5f, 10.2f, 13.8f, 3.5f, 12, 10.2f, 10.2f, 12, 3.5f});
                    break;
                case EDIT:
                    path(cv, new float[]{5, 19, 6, 15.5f, 16.5f, 5, 19, 7.5f, 8.5f, 18, 5, 19});
                    cv.drawLine(14.5f, 7, 17, 9.5f, p);
                    break;
                case TRASH:
                    cv.drawLine(4.5f, 6.5f, 19.5f, 6.5f, p);
                    path(cv, new float[]{6.5f, 6.5f, 7.5f, 20, 16.5f, 20, 17.5f, 6.5f});
                    path(cv, new float[]{9.5f, 6.5f, 9.5f, 4, 14.5f, 4, 14.5f, 6.5f});
                    cv.drawLine(10, 10, 10, 16.5f, p);
                    cv.drawLine(14, 10, 14, 16.5f, p);
                    break;
                case SOUND:
                    path(cv, new float[]{4, 10, 8, 10, 13, 5.5f, 13, 18.5f, 8, 14, 4, 14, 4, 10});
                    cv.drawArc(new RectF(14, 8.5f, 19.5f, 15.5f), -55, 110, false, p);
                    cv.drawArc(new RectF(15.5f, 6, 22, 18), -55, 110, false, p);
                    break;
                case SERVER:
                    cv.drawRoundRect(new RectF(4.5f, 4.5f, 19.5f, 10.5f), 2, 2, p);
                    cv.drawRoundRect(new RectF(4.5f, 13.5f, 19.5f, 19.5f), 2, 2, p);
                    cv.drawCircle(8, 7.5f, 1.1f, fill());
                    cv.drawCircle(8, 16.5f, 1.1f, fill());
                    break;
                case SUN:
                    cv.drawCircle(12, 12, 4.2f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        cv.drawLine(12 + (float) Math.cos(a) * 6.4f,
                                12 + (float) Math.sin(a) * 6.4f,
                                12 + (float) Math.cos(a) * 8.8f,
                                12 + (float) Math.sin(a) * 8.8f, p);
                    }
                    break;
                case REFRESH:
                    cv.drawArc(new RectF(5, 5, 19, 19), -40, 290, false, p);
                    path(cv, new float[]{19.5f, 4, 19.2f, 8.5f, 14.8f, 7.6f});
                    break;
                case LOCK:
                    cv.drawRoundRect(new RectF(5.5f, 10.5f, 18.5f, 20.5f), 2, 2, p);
                    cv.drawArc(new RectF(8, 4.5f, 16, 13), 180, 180, false, p);
                    cv.drawCircle(12, 14.5f, 1.5f, fill());
                    cv.drawLine(12, 15.5f, 12, 17.8f, p);
                    break;
                case CHEVRON:
                    path(cv, new float[]{9, 5, 16, 12, 9, 19});
                    break;
                case BACK:
                    path(cv, new float[]{15, 5, 8, 12, 15, 19});
                    break;
                case PIN:
                    cv.drawCircle(12, 10, 3.2f, p);
                    path(cv, new float[]{12, 21, 6.5f, 13.5f, 6.2f, 8.5f, 8.5f, 5, 15.5f, 5, 17.8f, 8.5f, 17.5f, 13.5f, 12, 21});
                    break;
                case BELL_RING:
                    cv.drawArc(new RectF(7, 5, 17, 17), 180, 180, false, p);
                    path(cv, new float[]{7, 12.5f, 7, 16.5f, 17, 16.5f, 17, 12.5f});
                    cv.drawLine(5.5f, 16.5f, 18.5f, 16.5f, p);
                    cv.drawArc(new RectF(10.5f, 17.5f, 13.5f, 20.5f), 0, 180, false, p);
                    cv.drawArc(new RectF(3.5f, 5.5f, 8, 12), 110, 140, false, p);
                    cv.drawArc(new RectF(16, 5.5f, 20.5f, 12), -70, 140, false, p);
                    break;
                case EYE:
                case EYE_OFF: {
                    Path t = new Path();
                    t.moveTo(2.5f, 12);
                    t.quadTo(12, 4.5f, 21.5f, 12);
                    t.quadTo(12, 19.5f, 2.5f, 12);
                    t.close();
                    cv.drawPath(t, p);
                    cv.drawCircle(12, 12, 3.2f, p);
                    if (kind == EYE_OFF) cv.drawLine(4.5f, 19.5f, 19.5f, 4.5f, p);
                    break;
                }
            }
            cv.restore();
        }

        private Paint fill() {
            Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
            f.setColor(color);
            f.setStyle(Paint.Style.FILL);
            return f;
        }

        private void path(Canvas cv, float[] pts) {
            Path t = new Path();
            t.moveTo(pts[0], pts[1]);
            for (int i = 2; i < pts.length; i += 2) t.lineTo(pts[i], pts[i + 1]);
            cv.drawPath(t, p);
        }
    }

    /** Header gradasi dengan pola bintang halus dan siluet kubah masjid. */
    public static class HeaderView extends View {
        private final Theme theme;
        private int style = 0; // 0 gradien, 1 solid, 2 minimal
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public HeaderView(Context c, Theme theme) { this(c, theme, 0); }
        public HeaderView(Context c, Theme theme, int style) {
            super(c);
            this.theme = theme;
            this.style = style;
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            if (style == 1) { p.setShader(null); p.setColor(theme.primary); }
            else if (style == 2) { p.setShader(null); p.setColor(theme.heroEnd); }
            else p.setShader(new LinearGradient(0, 0, w, h,
                    theme.heroStart, theme.heroEnd, Shader.TileMode.CLAMP));
            float r = h * 0.22f;
            Path bg = new Path();
            bg.moveTo(0, 0);
            bg.lineTo(w, 0);
            bg.lineTo(w, h - r);
            bg.quadTo(w, h, w - r, h);
            bg.lineTo(r, h);
            bg.quadTo(0, h, 0, h - r);
            bg.close();
            cv.drawPath(bg, p);
            p.setShader(null);

            // Pola bintang delapan halus.
            p.setColor(Color.argb(28, 255, 255, 255));
            float step = h * 0.42f;
            for (float x = step * 0.5f; x < w; x += step) {
                for (float y = step * 0.45f; y < h; y += step) {
                    star(cv, x, y, h * 0.085f);
                }
            }
            // Bulan sabit + bintang emas.
            p.setColor(theme.accent);
            float cx = w - h * 0.52f, cy = h * 0.34f, cr = h * 0.17f;
            Path crescent = new Path();
            crescent.addCircle(cx, cy, cr, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(cx + cr * 0.45f, cy - cr * 0.3f, cr * 0.85f, Path.Direction.CW);
            crescent.op(cut, Path.Op.DIFFERENCE);
            cv.drawPath(crescent, p);
            star(cv, cx + cr * 1.25f, cy - cr * 0.9f, cr * 0.42f);

            // Siluet kubah dan menara di dasar header.
            p.setColor(Color.argb(46, 0, 0, 0));
            float base = h;
            Path dome = new Path();
            float dcx = w * 0.78f, dw = w * 0.30f, dh = h * 0.52f;
            dome.moveTo(dcx - dw / 2, base);
            dome.cubicTo(dcx - dw / 2, base - dh * 0.55f, dcx - dw * 0.18f,
                    base - dh * 0.72f, dcx, base - dh);
            dome.cubicTo(dcx + dw * 0.18f, base - dh * 0.72f, dcx + dw / 2,
                    base - dh * 0.55f, dcx + dw / 2, base);
            dome.close();
            cv.drawPath(dome, p);
            cv.drawRect(dcx - 1.5f, base - dh - h * 0.10f, dcx + 1.5f, base - dh, p);
            cv.drawCircle(dcx, base - dh - h * 0.12f, h * 0.028f, p);
            float mx = w * 0.965f, mw = w * 0.022f;
            cv.drawRect(mx - mw / 2, base - h * 0.62f, mx + mw / 2, base, p);
            Path tip = new Path();
            tip.moveTo(mx - mw, base - h * 0.62f);
            tip.lineTo(mx, base - h * 0.80f);
            tip.lineTo(mx + mw, base - h * 0.62f);
            tip.close();
            cv.drawPath(tip, p);
        }

        private void star(Canvas cv, float cx, float cy, float r) {
            Path t = new Path();
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * i / 8 - Math.PI / 2;
                float rad = (i % 2 == 0) ? r : r * 0.45f;
                float x = cx + (float) Math.cos(a) * rad;
                float y = cy + (float) Math.sin(a) * rad;
                if (i == 0) t.moveTo(x, y); else t.lineTo(x, y);
            }
            t.close();
            cv.drawPath(t, p);
        }
    }

    /** Cincin progres hitung mundur menuju sholat berikutnya. */
    public static class RingView extends View {
        private final Theme theme;
        private float fraction = 0f;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public RingView(Context c, Theme theme) {
            super(c);
            this.theme = theme;
        }

        public void setFraction(float f) {
            fraction = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float stroke = Math.min(w, h) * 0.085f;
            RectF rect = new RectF(stroke, stroke, w - stroke, h - stroke);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Color.argb(70, 255, 255, 255));
            cv.drawArc(rect, 0, 360, false, p);
            p.setColor(theme.accent);
            cv.drawArc(rect, -90, 360 * fraction, false, p);
        }
    }

    /** Gelombang suara kecil untuk keadaan mikrofon mendengarkan. */
    public static class WaveView extends View {
        private final Theme theme;
        private float level = 0.2f;
        private long phase = 0;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public WaveView(Context c, Theme theme) { super(c); this.theme = theme; }
        public void setLevel(float l) {
            level = Math.max(0.08f, Math.min(1f, l));
            phase++;
            invalidate();
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            int bars = 18;
            float bw = w / bars;
            p.setStyle(Paint.Style.FILL);
            p.setColor(theme.primary);
            for (int i = 0; i < bars; i++) {
                double wave = 0.35 + 0.65 * Math.abs(Math.sin(i * 0.85 + phase * 0.7));
                float bh = Math.max(h * 0.12f, h * level * (float) wave);
                float x = i * bw + bw * 0.28f;
                cv.drawRoundRect(new RectF(x, (h - bh) / 2f, x + bw * 0.44f, (h + bh) / 2f),
                        bw * 0.22f, bw * 0.22f, p);
            }
        }
    }

    /** Ilustrasi lonceng + bulan untuk keadaan kosong. */
    public static class EmptyView extends View {
        private final Theme theme;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public EmptyView(Context c, Theme theme) {
            super(c);
            this.theme = theme;
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) * 0.46f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(theme.chipBg);
            cv.drawCircle(cx, cy, r, p);
            p.setColor(theme.accent);
            float cr = r * 0.34f;
            Path crescent = new Path();
            crescent.addCircle(cx - r * 0.12f, cy - r * 0.10f, cr, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(cx - r * 0.12f + cr * 0.45f, cy - r * 0.10f - cr * 0.3f,
                    cr * 0.85f, Path.Direction.CW);
            crescent.op(cut, Path.Op.DIFFERENCE);
            cv.drawPath(crescent, p);
            // Lonceng kecil.
            p.setColor(theme.primary);
            float bx = cx + r * 0.30f, by = cy + r * 0.28f, br = r * 0.30f;
            Path bell = new Path();
            bell.moveTo(bx - br, by + br * 0.7f);
            bell.cubicTo(bx - br * 0.8f, by - br * 0.4f, bx - br * 0.5f,
                    by - br, bx, by - br);
            bell.cubicTo(bx + br * 0.5f, by - br, bx + br * 0.8f,
                    by - br * 0.4f, bx + br, by + br * 0.7f);
            bell.close();
            cv.drawPath(bell, p);
            cv.drawCircle(bx, by + br * 0.95f, br * 0.22f, p);
            // Bintang-bintang kecil.
            p.setColor(theme.accent);
            star(cv, cx - r * 0.62f, cy - r * 0.55f, r * 0.10f);
            star(cv, cx + r * 0.60f, cy - r * 0.48f, r * 0.08f);
            star(cv, cx + r * 0.05f, cy + r * 0.62f, r * 0.07f);
        }

        private void star(Canvas cv, float cx, float cy, float r) {
            Path t = new Path();
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4 - Math.PI / 2;
                float rad = (i % 2 == 0) ? r : r * 0.42f;
                float x = cx + (float) Math.cos(a) * rad;
                float y = cy + (float) Math.sin(a) * rad;
                if (i == 0) t.moveTo(x, y); else t.lineTo(x, y);
            }
            t.close();
            cv.drawPath(t, p);
        }
    }
}
