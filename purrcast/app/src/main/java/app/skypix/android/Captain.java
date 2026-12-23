package app.skypix.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import app.skypix.core.Icon;

/** Captain Whiskers, the Supercat: a masked cat whose checked cape gains one check for every day of the streak, and does something for every weather. */
final class Captain extends View {
    static final int GRIN = 0, SMILE = 1, WINDY = 2, HOT = 3, RAIN = 4, STORM = 5, HAZE = 6, NIGHT = 7, COLD = 8, SMIRK = 9, PROUD = 10, SHOCKED = 11;

    /** Per look (HeroCat looks 0 to 7): cloth, lighter check, dark side, lines. */
    private static final int[][] CLOTH = {
            {0xFFA32E3A, 0xFFC74C55, 0xFF651B25, 0xFFFFE3D6}, {0xFF2C62D8, 0xFF4F86F2, 0xFF1A3C8C, 0xFFDCE8FF}, {0xFF6D45C9, 0xFF8A63E0, 0xFF452A8C, 0xFFE9DEFF},
            {0xFF0E8F68, 0xFF22B083, 0xFF07563E, 0xFFD9FFF0}, {0xFFD43C78, 0xFFEC6699, 0xFF8E1F4D, 0xFFFFE0EC}, {0xFF3A3F49, 0xFF535A67, 0xFF0B5E41, 0xFF3DF5D0},
            {0xFF3A3F49, 0xFF535A67, 0xFF0B5E41, 0xFF3DF5D0}, {0xFFE5484D, 0xFFF7F2EC, 0xFFA3201F, 0xFFFFD34D}};
    private static final int INK = 0xFF15151B, WHITE = 0xFFFFFFFF, GOLD = 0xFFFFD34D;
    private static final String TEETH = "M42 87Q64 95 86 87Q84 107 64 107Q44 107 42 87Z", SMILING = "M44 88Q54 99 64 89Q74 99 84 88";

    private final Art art = new Art();
    private final Paint gapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path even = new Path(), odd = new Path(), lines = new Path(), gap = new Path();
    private final float[] a = new float[2];
    private int look = 2, mood = SMILE, days = 10;
    private boolean mini, moving;
    private float grown = -1;
    private long hopAt, last;

    Captain(Context c) {
        super(c);
        gapPaint.setStyle(Paint.Style.STROKE);
        gapPaint.setStrokeWidth(2.5f);
        gapPaint.setPathEffect(new DashPathEffect(new float[]{4, 4}, 0));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** What the Captain does in this weather; {@code late} is bedtime, so that he is not asleep all evening. */
    static int mood(Icon ic, int streak, boolean late) {
        if (ic != null) switch (ic) {
            case WIND: case BREEZY: return WINDY;
            case SWEAT: case SHADES: return HOT;
            case RAIN: case DRIZZLE: case UMBRELLA: return RAIN;
            case STORM: case DISASTER: return STORM;
            case MASK: return HAZE;
            case SNOW: case SHIVER: return COLD;
            default:
        }
        return late ? NIGHT : streak >= 14 ? GRIN : SMILE;
    }

    void set(int look, int mood, int days) {
        this.look = look;
        this.mood = mood;
        this.days = days;
        if (grown < 0 || Motion.off(getContext())) grown = days;
        invalidate();
    }

    /** For the pictures on widgets: head, mask and a scrap of cape, readable at 40dp. */
    void small() { mini = true; }

    void run(boolean on) {
        boolean go = on && !Motion.off(getContext());
        if (go == moving) return;
        moving = go;
        last = 0;
        invalidate();
    }

    void hop() {
        if (Motion.off(getContext())) return;
        hopAt = android.os.SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        long now = android.os.SystemClock.uptimeMillis();
        boolean hopping = now - hopAt < 620;
        if (moving || hopping) {
            grown += (days - grown) * Math.min(1, (last == 0 ? 0 : now - last) * .006f);
            last = now;
        } else grown = days;
        float s = Math.min(getWidth(), getHeight()) / 240f;
        canvas.save();
        canvas.scale(s, s);
        paint(canvas, moving ? now % 3600000 + 1 : 0, hopping ? (now - hopAt) / 620f : 0);
        canvas.restore();
        if (hopping) postInvalidateOnAnimation();
        else if (moving) postInvalidateDelayed(33);
    }

    private static float sin(double v) { return (float) Math.sin(v); }

    /** On a 240 grid. {@code t} is milliseconds, 0 for a still picture; {@code hop} runs from 0 to 1. */
    void paint(Canvas c, float t, float hop) {
        art.on(c);
        int[] p = CLOTH[look];
        int main = p[0], deep = p[2], ln = Art.alpha(p[3], .75f), m = mood;
        boolean still = t == 0, wrap = m == STORM || m == COLD, tucked = m == NIGHT || wrap || m == RAIN;
        c.save();
        c.translate(0, -22 * sin(hop * Math.PI));
        if (m == WINDY && !mini) { c.translate(-26, 26); c.scale(.88f, .88f); }
        c.rotate(5 * sin(hop * 2 * Math.PI), 120, 220);

        if (!mini && !tucked) {
            c.save();
            c.rotate(still ? 0 : 7 * sin(t / 520), 166, 196);
            art.line("M166 196C196 200 214 184 208 162C205 150 192 152 193 162", 11, Art.FUR);
            art.line("M208 164C206 150 192 151 193 162", 11, Art.STRIPE);
            c.restore();
        }
        if (!tucked) cape(c, p, t);
        if (m == RAIN) art.fill("M82 236C68 200 58 150 62 108C66 78 90 64 120 64C150 64 174 78 178 108C182 150 172 200 158 236Z", deep);
        if (!mini && m != NIGHT && !wrap) body(main);
        if (!mini && (m == GRIN || m == SMILE || m == WINDY || m == HAZE)) {
            art.line("M94 142C70 148 64 172 88 182M146 142C170 148 176 172 152 182", 16, Art.FUR);
            art.line("M75 158l9 3M74 166l8 0M165 158l-9 3M166 166l-8 0", 3.5f, Art.STRIPE);
        }
        if (!mini && m == HOT) {
            art.line("M94 142C70 148 64 172 88 182", 16, Art.FUR);
            c.save();
            c.rotate(still ? 0 : 9 * sin(t / 130), 146, 146);
            art.line("M146 146C168 152 186 140 194 122", 16, Art.FUR);
            art.fill("M190 128L176 84L206 72L236 84L226 116Z", main);
            art.line("M184 108L231 100M181 96L234 90M192 78L199 124M206 72L208 121M221 78L217 118", 3, ln);
            art.dot(194, 124, 9.5f, Art.FUR);
            c.restore();
        }
        if (m == NIGHT) {
            art.fill("M34 176C34 150 78 146 124 146C176 146 226 152 226 188C226 224 176 228 124 228C78 228 34 224 34 176Z", main);
            art.line("M70 150Q58 188 72 226M106 147Q94 188 108 228M142 147Q130 188 144 228M178 150Q168 188 180 226M40 168Q130 156 222 172M36 190Q130 180 226 194M46 210Q130 206 218 212", 4, ln);
            art.fill("M206 160C232 166 232 214 204 220C216 206 216 176 206 160Z", deep);
        }

        c.save();
        c.translate(0, still ? 0 : 1.3f * sin(t / 700) + (m == STORM ? 1.2f * sin(t / 24) : 0));
        if (m == NIGHT) { c.translate(-26, 82); c.rotate(-7, 120, 80); }
        else if (wrap) c.translate(0, 12);
        else if (m == RAIN || mini) c.translate(0, 26);
        if (m != RAIN && m != NIGHT) {
            art.fill("M66 82L34 70L42 88L30 98L66 94Z", deep);
            art.fill("M174 82L206 70L198 88L210 98L174 94Z", deep);
        }
        c.save();
        c.translate(52.8f, 14);
        c.scale(1.05f, 1.05f);
        face(deep, t);
        c.restore();
        if (m == HAZE) {
            art.fill("M64 94Q120 82 176 94L168 122Q120 160 72 122Z", main);
            art.line("M70 106Q120 95 171 106M76 121Q120 112 165 121M92 91L98 133M120 88V142M148 91L142 133", 3.5f, ln);
        }
        c.restore();

        if (m == RAIN) {
            art.fill("M52 236C34 160 40 98 57 74C58 44 70 24 81 26C92 28 100 38 106 46Q120 42 134 46C140 38 148 28 159 26C170 24 182 44 183 74C200 98 206 160 188 236L158 236C172 200 182 150 178 108C174 78 150 64 120 64C90 64 66 78 62 108C58 150 68 200 82 236Z", main);
            art.line("M120 44V64M84 30L92 70M156 30L148 70M57 78L70 92M183 78L170 92M45 118L62 122M195 118L178 122M43 154L63 156M197 154L177 156M46 190L70 190M194 190L170 190M52 222L77 220M188 222L163 220M66 236C48 180 46 128 60 92C72 62 94 54 120 54C146 54 168 62 180 92C194 128 192 180 174 236", 3.5f, ln);
            art.line("M82 236C68 200 58 150 62 108C66 78 90 64 120 64C150 64 174 78 178 108C182 150 172 200 158 236", 5, deep);
            art.dot(66, 150, 11, Art.FUR);
            art.dot(174, 150, 11, Art.FUR);
            c.save();
            c.translate(0, still ? 0 : t / 14 % 40 - 20);
            art.line("M8 30l-5 18M22 96l-5 18M228 40l-5 18M236 118l-5 18M12 168l-5 18M226 188l-5 18", 4, 0xFF8FC4FF);
            c.restore();
        } else if (wrap) {
            art.fill("M54 104Q120 124 186 104C214 150 206 214 186 232H54C34 214 26 150 54 104Z", main);
            art.line("M50 128Q120 148 190 128M42 156Q120 176 198 156M42 184Q120 204 198 184M48 212Q120 226 192 212M84 112Q70 170 82 232M120 118V232M156 112Q170 170 158 232", 4, ln);
            art.fill("M54 104Q120 124 186 104L190 116Q120 138 50 116Z", deep);
            if (m == STORM) art.fill("M214 14L192 60H208L196 96L230 46H212L224 14Z", GOLD);
        } else if (m == NIGHT) art.line("M186 104H204L186 124H204M212 78H226L212 94H226", 5, 0xFFB388FF);
        else if (m != HAZE && !mini) {
            art.fill("M96 122Q120 138 144 122L148 132Q120 150 92 132Z", deep);
            art.fill("M120 134L104 154L112 160L122 144L132 160L140 152Z", deep);
            art.dot(120.5f, 137, 7.5f, GOLD);
        }
        c.restore();
    }

    private void body(int main) {
        art.line("M104 184V220M136 184V220", 22, Art.FUR);
        art.fill("M92 231a16 13 0 0 1 28-9V232H92zM120 222a16 13 0 0 1 28 9V232H120z", Art.FUR);
        art.line("M100 226v5M107 224v7M133 224v7M140 226v5", 2.5f, Art.TOES);
        art.fill("M88 138C88 120 152 120 152 138L149 190C149 206 91 206 91 190Z", Art.FUR);
        art.fill("M97 126V140Q97 150 90 152L91 184Q120 194 149 184L150 152Q143 150 143 140V126L133 128Q120 150 107 128Z", 0xFFF7F7FA);
        art.fill("M91 184Q120 194 149 184L149 190C149 206 91 206 91 190Z", main);
        art.line("M91 184Q120 194 149 184", 5, GOLD);
        art.oval(120, 172, 8.5f, 7, main);
        art.dot(109, 163.5f, 3.7f, main);
        art.dot(116.5f, 158.5f, 3.9f, main);
        art.dot(124.5f, 158.5f, 3.9f, main);
        art.dot(131.5f, 163.5f, 3.7f, main);
    }

    private void face(int deep, float t) {
        int m = mood;
        art.head();
        art.fill("M13 62Q30 47 50 53Q64 58 78 53Q98 47 115 62L114.5 76Q104 88 88 85Q74 82 64 73Q54 82 40 85Q24 88 13.5 76Z", deep);
        if (m == STORM || m == SHOCKED) {
            art.dot(40, 66, 14, WHITE);
            art.dot(88, 66, 14, WHITE);
            art.dot(40, 66, 3.8f, INK);
            art.dot(88, 66, 3.8f, INK);
        } else if (m == HOT || m == NIGHT || m == PROUD) {
            art.line("M29 66Q40 76 51 66M77 66Q88 76 99 66", 4.6f, WHITE);
        } else if (m == RAIN) {
            art.oval(40, 69, 11.5f, 11, WHITE);
            art.oval(88, 69, 11.5f, 11, WHITE);
            art.dot(42, 71, 6, INK);
            art.dot(86, 71, 6, INK);
            art.line("M25 62L50 53M103 62L78 53", 4.5f, INK);
        } else {
            boolean blink = t > 0 && t % 3900 < 160;
            float gaze = m == SMIRK ? 4 : t == 0 ? 0 : sin(t / 2100) > .6 ? 3 : sin(t / 2100) < -.7 ? -3 : 0;
            art.oval(40, 67, 12, blink ? 2 : 11.5f, WHITE);
            art.oval(88, 67, 12, blink ? 2 : 11.5f, WHITE);
            if (!blink) {
                art.dot(41 + gaze, 67, 6.4f, INK);
                art.dot(87 + gaze, 67, 6.4f, INK);
                art.dot(38.8f + gaze, 64, 2.2f, WHITE);
                art.dot(84.8f + gaze, 64, 2.2f, WHITE);
            }
        }
        art.nose(INK);
        if (m == GRIN || m == WINDY || m == PROUD) {
            art.fill(TEETH, WHITE);
            art.line(TEETH, 3.6f, INK);
            art.line("M53 91V105M64 91.5V107M75 91V105", 2, INK);
        } else if (m == SMILE || m == NIGHT) art.line(SMILING, 4.2f, INK);
        else if (m == SMIRK) art.line("M50 93Q68 101 84 86", 4.2f, INK);
        else if (m == SHOCKED) art.oval(64, 97, 7, 8, 0xFF5A2222);
        else if (m == RAIN) art.line("M50 101Q64 90 78 101", 4.2f, INK);
        else if (m == HOT) {
            art.fill("M45 87Q64 95 83 87Q82 102 64 102Q46 102 45 87Z", 0xFF5A2222);
            art.fill("M56 96Q64 91 72 96V107Q64 115 56 107Z", 0xFFEF7F9D);
        }
        if ((look == 7 || look == 5) && m != RAIN) {
            art.fill("M24 38C26 4 78-16 110 12C122 24 126 38 124 52L110 50C108 40 104 34 100 32L104 42Z", 0xFFE5484D);
            art.fill("M22 34Q64 12 106 32Q114 38 108 47Q64 28 24 49Q14 42 22 34Z", WHITE);
            art.dot(119, 56, 10, WHITE);
        }
        if (m == HOT) art.fill("M6 32q8 12 8 18a8 8 0 0 1-16 0q0-6 8-18z", 0xFF7FD3FF);
    }

    /** A point of the cape: {@code u} across, {@code v} down. */
    private void at(float u, float v, float t) {
        if (mood == WINDY) {
            a[0] = 128 + v * 122;
            a[1] = 116 + u * 24 + (u - .4f) * v * 62 - v * 18 + sin(t / 170 - v * 5) * 10.8f * v;
            return;
        }
        float half = 24 + (78 + 9 * Math.max(0, Math.min(20, grown - 30)) / 10) * (float) Math.pow(v, .8), s = u * 2 - 1, ph = t / 445;
        a[0] = 120 + s * half + sin(ph - v * 2.6) * 3.4f * v;
        a[1] = 122 + v * 106 - (float) Math.pow(Math.abs(s), 2.2) * v * 9 + sin(ph * 1.3 + u * 7) * 1.7f * v;
    }

    private void go(Path p, float col, float row, float t, boolean move) {
        at(col, row, t);
        if (move) p.moveTo(a[0], a[1]);
        else p.lineTo(a[0], a[1]);
    }

    private void cell(Path p, int col, int row, float cols, float full, float t) {
        go(p, col / cols, row / full, t, true);
        go(p, (col + 1) / cols, row / full, t, false);
        go(p, (col + 1) / cols, (row + 1) / full, t, false);
        go(p, col / cols, (row + 1) / full, t, false);
        p.close();
    }

    private void cape(Canvas c, int[] p, float t) {
        // 10 checks a row, at most 5 rows: past day 50 the cape is full
        int cols = mini ? 4 : 10, n = mini ? 8 : Math.max(1, Math.min(50, Math.round(grown))), rows = (n + cols - 1) / cols, full = mini ? 2 : Math.max(3, rows);
        even.rewind();
        odd.rewind();
        lines.rewind();
        gap.rewind();
        for (int r = 0; r < rows; r++) for (int k = 0; k < cols; k++) {
            int i = r * cols + k;
            if (i >= n) {
                if (i == n && !mini) cell(gap, k, r, cols, full, t);
                break;
            }
            cell((r + k) % 2 == 1 ? odd : even, k, r, cols, full, t);
            go(lines, (k + .5f) / cols, r / (float) full, t, true);
            go(lines, (k + .5f) / cols, (r + 1) / (float) full, t, false);
            go(lines, k / (float) cols, (r + .5f) / full, t, true);
            go(lines, (k + 1f) / cols, (r + .5f) / full, t, false);
        }
        art.fill(even, p[1]);
        art.fill(odd, p[0]);
        art.line(lines, mini ? 4 : 2, Art.alpha(p[3], .8f));
        gapPaint.setColor(p[3]);
        c.drawPath(gap, gapPaint);
    }
}
