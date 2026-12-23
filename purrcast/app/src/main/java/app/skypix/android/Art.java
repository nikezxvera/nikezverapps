package app.skypix.android;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.HashMap;

/** Flat shapes written as SVG path text, read once and kept, plus the Noto cat head that the weather cat and Captain Whiskers share. */
final class Art {
    static final int FUR = 0xFFFFC022, STRIPE = 0xFFFF9B31, TOES = 0xFFF0962A;

    private static final HashMap<String, Path> PATHS = new HashMap<String, Path>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Canvas c;

    Art() {
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    Art on(Canvas canvas) {
        c = canvas;
        return this;
    }

    void fill(String d, int color) { fill(path(d), color); }

    void fill(Path d, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(d, p);
    }

    void line(String d, float width, int color) { line(path(d), width, color); }

    void line(Path d, float width, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawPath(d, p);
    }

    void oval(float cx, float cy, float rx, float ry, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, p);
    }

    void dot(float cx, float cy, float r, int color) { oval(cx, cy, r, r, color); }

    static int alpha(int color, float a) { return (color & 0xFFFFFF) | Math.round(255 * Math.max(0, Math.min(1, a))) << 24; }

    /** Ears, head, stripes, whiskers: the Noto cat face without eyes, nose and mouth, on its own 128 grid. */
    void head() {
        fill("M53.72 42.6C46.3 23.4 30.1 10.34 23.87 8.39c-2.35-.74-5.3-.81-6.63 1.35-3.36 5.45-7.66 22.95 1.85 47.78zM79.9 29.22c8.08-12.41 19.38-20.75 24.07-22.24 2.32-.74 5.02-.62 6.34 1.55 3.32 5.45 6.13 22.24-.42 45.75L85.96 42.74z", FUR);
        fill("M114.67 70.19C112.71 44.22 94.44 26.3 64 26.3S15.25 45.33 13.45 71.31c-1.05 15.14 4.58 28.63 15.91 36.32 7.46 5.07 17.88 7.88 34.77 7.88 17.18 0 27.03-3.71 34.49-8.73 12.43-8.35 17.18-21.67 16.05-36.59z", FUR);
        fill("M36.12 34.21c1.54-1.29 2.29-2.55.6-5.16-2.62-4.05-7.33-8.78-9.16-10.23-3-2.38-5.32-3.18-6.21.65-1.65 7.08-1.52 16.69.25 21.99.62 1.87 2.54 2.86 4.02 1.57zM97.55 38.23c2.43 2.43 4.41 4.06 5.84 5.61.95 1.03 2.69.56 2.97-.82 2.45-11.8 1.67-21.86 0-24.5-.8-1.26-2.29-1.59-3.65-1.13-2.44.81-8.66 5.45-13.05 12.22-.51.79-.32 1.85.46 2.38 1.58 1.07 4.34 3.14 7.43 6.24z", 0xFFFFD1D1);
        fill("M54.12 45.02c1.13.96 3.42.82 4.75-.72 1.61-1.87 3.29-8.17 2.24-17.91-4.67.17-9.09.84-13.21 1.97 3.33 5.46 4.13 14.88 6.22 16.66zm19.76 0c-1.13.96-3.42.82-4.75-.72-1.61-1.87-3.29-8.17-2.24-17.91 4.67.17 9.09.84 13.21 1.97-3.33 5.46-4.13 14.88-6.22 16.66z", STRIPE);
        line("M6.7 71.03c.34.41 4.41.35 14.36 5.07M2.9 82.86s6.42-2.24 17.46-.28M8.81 92.29s2.74-1.38 12.67-2.25m99.39-22.53s-3.41.33-13.94 6.34m15.49 4.64s-5.09-.36-16.05 1.97m14.08 8.59s-4.83-1.71-14.78-2.25", 3, 0xFF9E9E9E);
    }

    void nose(int color) {
        fill("M55.67 77.75c-.05-3.08 4.37-4.55 8.54-4.62 4.18-.07 8.68 1.29 8.73 4.37.05 3.08-5.22 7.13-8.54 7.13-3.31 0-8.67-3.81-8.73-6.88z", color);
    }

    // ---- SVG path text ----

    static Path path(String d) {
        synchronized (PATHS) {
            Path p = PATHS.get(d);
            if (p == null) PATHS.put(d, p = new Reader(d).read());
            return p;
        }
    }

    /** M L H V C S Q T A Z in both cases, which is all the drawings use. */
    private static final class Reader {
        private final String s;
        private int i;

        Reader(String s) { this.s = s; }

        private void gap() { while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == ',')) i++; }

        private boolean number() {
            gap();
            if (i >= s.length()) return false;
            char ch = s.charAt(i);
            return ch == '-' || ch == '.' || (ch >= '0' && ch <= '9');
        }

        private float num() {
            gap();
            int from = i;
            boolean dot = false;
            if (s.charAt(i) == '-') i++;
            for (; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch == '.' && !dot) dot = true;
                else if (ch < '0' || ch > '9') break;
            }
            return Float.parseFloat(s.substring(from, i));
        }

        /** An arc flag is a single 0 or 1 and may touch the next number. */
        private boolean flag() {
            gap();
            return s.charAt(i++) == '1';
        }

        Path read() {
            Path p = new Path();
            float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
            char cmd = 'M', last = ' ';
            while (true) {
                gap();
                if (i >= s.length()) return p;
                if (!number()) cmd = s.charAt(i++);
                boolean rel = Character.isLowerCase(cmd);
                float ox = rel ? x : 0, oy = rel ? y : 0;
                char up = Character.toUpperCase(cmd);
                switch (up) {
                    case 'M':
                        x = ox + num();
                        y = oy + num();
                        p.moveTo(x, y);
                        sx = x;
                        sy = y;
                        cmd = rel ? 'l' : 'L';
                        break;
                    case 'L':
                        x = ox + num();
                        y = oy + num();
                        p.lineTo(x, y);
                        break;
                    case 'H':
                        x = ox + num();
                        p.lineTo(x, y);
                        break;
                    case 'V':
                        y = oy + num();
                        p.lineTo(x, y);
                        break;
                    case 'C': case 'S': {
                        float ax = x, ay = y;
                        if (up == 'C') { ax = ox + num(); ay = oy + num(); }
                        else if (last == 'C' || last == 'S') { ax = 2 * x - cx; ay = 2 * y - cy; }
                        cx = ox + num();
                        cy = oy + num();
                        x = ox + num();
                        y = oy + num();
                        p.cubicTo(ax, ay, cx, cy, x, y);
                        break;
                    }
                    case 'Q': case 'T':
                        if (up == 'Q') { cx = ox + num(); cy = oy + num(); }
                        else { boolean q = last == 'Q' || last == 'T'; cx = q ? 2 * x - cx : x; cy = q ? 2 * y - cy : y; }
                        x = ox + num();
                        y = oy + num();
                        p.quadTo(cx, cy, x, y);
                        break;
                    case 'A': {
                        float rx = num(), ry = num();
                        num();
                        boolean large = flag(), sweep = flag();
                        float tx = ox + num(), ty = oy + num();
                        arc(p, x, y, rx, ry, large, sweep, tx, ty);
                        x = tx;
                        y = ty;
                        break;
                    }
                    case 'Z':
                        p.close();
                        x = sx;
                        y = sy;
                        break;
                    default:
                        throw new IllegalArgumentException("path " + cmd + " in " + s);
                }
                last = up;
            }
        }

        private static void arc(Path p, float x1, float y1, float rx, float ry, boolean large, boolean sweep, float x2, float y2) {
            double dx = (x1 - x2) / 2, dy = (y1 - y2) / 2, l = dx * dx / (rx * rx) + dy * dy / (ry * ry);
            if (l > 1) { rx *= Math.sqrt(l); ry *= Math.sqrt(l); }
            double a = rx * rx * dy * dy + ry * ry * dx * dx, q = Math.sqrt(Math.max(0, (rx * rx * (double) (ry * ry) - a) / a)) * (large == sweep ? -1 : 1);
            double ux = q * rx * dy / ry, uy = -q * ry * dx / rx, cx = ux + (x1 + x2) / 2, cy = uy + (y1 + y2) / 2;
            double t1 = Math.toDegrees(Math.atan2((dy - uy) / ry, (dx - ux) / rx)), t2 = Math.toDegrees(Math.atan2((-dy - uy) / ry, (-dx - ux) / rx)), d = t2 - t1;
            if (sweep && d < 0) d += 360;
            if (!sweep && d > 0) d -= 360;
            p.arcTo((float) cx - rx, (float) cy - ry, (float) cx + rx, (float) cy + ry, (float) t1, (float) d, false);
        }
    }
}
