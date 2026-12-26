package app.skypix.core;

/** Reads SVG path text (M L H V C S Q T A Z in both cases, which is all the drawings use), so the app and the preview tool share one outline. */
public final class PathText {
    /** Whatever turns the outline into a shape. */
    public interface Sink {
        void move(float x, float y);
        void line(float x, float y);
        void quad(float ax, float ay, float x, float y);
        void cubic(float ax, float ay, float bx, float by, float x, float y);
        void close();
    }

    private final String s;
    private int i;

    private PathText(String s) { this.s = s; }

    public static void read(String d, Sink to) { new PathText(d).run(to); }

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

    private void run(Sink p) {
        float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
        char cmd = 'M', last = ' ';
        while (true) {
            gap();
            if (i >= s.length()) return;
            if (!number()) cmd = s.charAt(i++);
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            char up = Character.toUpperCase(cmd);
            switch (up) {
                case 'M':
                    x = ox + num();
                    y = oy + num();
                    p.move(x, y);
                    sx = x;
                    sy = y;
                    cmd = rel ? 'l' : 'L';
                    break;
                case 'L':
                    x = ox + num();
                    y = oy + num();
                    p.line(x, y);
                    break;
                case 'H':
                    x = ox + num();
                    p.line(x, y);
                    break;
                case 'V':
                    y = oy + num();
                    p.line(x, y);
                    break;
                case 'C': case 'S': {
                    float ax = x, ay = y;
                    if (up == 'C') { ax = ox + num(); ay = oy + num(); }
                    else if (last == 'C' || last == 'S') { ax = 2 * x - cx; ay = 2 * y - cy; }
                    cx = ox + num();
                    cy = oy + num();
                    x = ox + num();
                    y = oy + num();
                    p.cubic(ax, ay, cx, cy, x, y);
                    break;
                }
                case 'Q': case 'T':
                    if (up == 'Q') { cx = ox + num(); cy = oy + num(); }
                    else { boolean q = last == 'Q' || last == 'T'; cx = q ? 2 * x - cx : x; cy = q ? 2 * y - cy : y; }
                    x = ox + num();
                    y = oy + num();
                    p.quad(cx, cy, x, y);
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

    private static void arc(Sink p, float x1, float y1, float rx, float ry, boolean large, boolean sweep, float x2, float y2) {
        double dx = (x1 - x2) / 2, dy = (y1 - y2) / 2, l = dx * dx / (rx * rx) + dy * dy / (ry * ry);
        if (l > 1) { rx *= Math.sqrt(l); ry *= Math.sqrt(l); }
        double a = rx * rx * dy * dy + ry * ry * dx * dx, q = Math.sqrt(Math.max(0, (rx * rx * (double) (ry * ry) - a) / a)) * (large == sweep ? -1 : 1);
        double ux = q * rx * dy / ry, uy = -q * ry * dx / rx, cx = ux + (x1 + x2) / 2, cy = uy + (y1 + y2) / 2;
        double t1 = Math.toDegrees(Math.atan2((dy - uy) / ry, (dx - ux) / rx)), t2 = Math.toDegrees(Math.atan2((-dy - uy) / ry, (-dx - ux) / rx)), d = t2 - t1;
        if (sweep && d < 0) d += 360;
        if (!sweep && d > 0) d -= 360;
        // an arc is drawn as curves of at most a quarter turn
        int n = Math.max(1, (int) Math.ceil(Math.abs(d) / 90 - 1e-6));
        double step = Math.toRadians(d / n), k = 4 / 3.0 * Math.tan(step / 4), a0 = Math.toRadians(t1);
        for (int m = 0; m < n; m++) {
            double b0 = a0 + step * m, b1 = b0 + step, c0 = Math.cos(b0), s0 = Math.sin(b0), c1 = Math.cos(b1), s1 = Math.sin(b1);
            p.cubic((float) (cx + rx * (c0 - k * s0)), (float) (cy + ry * (s0 + k * c0)), (float) (cx + rx * (c1 + k * s1)), (float) (cy + ry * (s1 - k * c1)),
                    m == n - 1 ? x2 : (float) (cx + rx * c1), m == n - 1 ? y2 : (float) (cy + ry * s1));
        }
    }
}
