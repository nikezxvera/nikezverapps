package app.skypix.tools;

import app.skypix.core.*;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.*;
import java.util.*;

/**
 * Draws every widget at every size, weather and setting and checks what a person would complain about: words that leave the widget,
 * words on top of each other, a crash on missing numbers, and an unlock animation that does not come to rest.
 */
public final class WidgetsTest {
    private static final int[] KINDS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 18, 19, 20, 21, 22};
    private static final int[][] SIZES = {{110, 110}, {158, 158}, {190, 180}, {158, 246}, {158, 334}, {248, 158}, {250, 110}, {292, 140}, {338, 158}, {338, 246}, {338, 334}, {380, 200}, {600, 280}};
    static int checks, bad;
    /** One line for each widget and size is enough to find it. */
    private static final Set<String> SAID = new HashSet<String>();
    static final AwtGfx RULER = new AwtGfx(4, 4, "own");

    /** Notes where every word lands, in widget pixels. */
    static final class Recorder implements InvocationHandler {
        final Deque<AffineTransform> stack = new ArrayDeque<AffineTransform>();
        AffineTransform at = new AffineTransform();
        final List<Rectangle2D> boxes = new ArrayList<Rectangle2D>();
        final List<String> words = new ArrayList<String>();
        final StringBuilder all = new StringBuilder();
        int clips;

        @Override public Object invoke(Object p, Method m, Object[] a) {
            String n = m.getName();
            all.append(n).append(a == null ? "" : Arrays.deepToString(a)).append(';');
            if (n.equals("textWidth")) return RULER.textWidth((String) a[0], (Float) a[1], (Integer) a[2]);
            if (n.equals("hasEmoji")) return Boolean.TRUE;
            if (n.equals("push")) {
                stack.push(new AffineTransform(at));
                at.translate((Float) a[0], (Float) a[1]);
                at.rotate(Math.toRadians((Float) a[4]));
                at.scale((Float) a[2], (Float) a[3]);
            } else if (n.equals("pop")) at = stack.pop();
            else if (n.equals("clipRoundRect")) clips++;
            else if (n.equals("restoreClip")) clips--;
            else if (n.equals("text")) {
                float size = (Float) a[3], w = RULER.textWidth((String) a[0], size, (Integer) a[4]), x = (Float) a[1], y = (Float) a[2];
                int al = (Integer) a[5];
                x -= al == Gfx.RIGHT ? w : al == Gfx.CENTER ? w / 2 : 0;
                Point2D p0 = at.transform(new Point2D.Float(x, y - size * .68f), null), p1 = at.transform(new Point2D.Float(x + w, y), null);
                boxes.add(new Rectangle2D.Double(p0.getX(), p0.getY(), p1.getX() - p0.getX(), p1.getY() - p0.getY()));
                words.add((String) a[0]);
            }
            Class<?> r = m.getReturnType();
            return r == boolean.class ? Boolean.FALSE : r == float.class ? (Object) 0f : r == int.class ? (Object) 0 : null;
        }
    }

    static Recorder draw(int kind, int w, int h, boolean dark, Cards.Data d) {
        Recorder r = new Recorder();
        Cards.render((Gfx) Proxy.newProxyInstance(Gfx.class.getClassLoader(), new Class<?>[]{Gfx.class}, r), kind, w, h, 1, dark, d);
        return r;
    }

    static void check(boolean ok, String what) {
        checks++;
        if (ok) return;
        bad++;
        String kind = what.replaceAll("^(.*? \\d+x\\d+) .*", "$1");
        if (SAID.add(kind)) System.out.println("BAD " + what);
    }

    static void words(int kind, int w, int h, Cards.Data d, String how) {
        String name = Cards.title(kind) + " " + w + "x" + h + " " + how;
        Recorder r;
        try {
            r = draw(kind, w, h, false, d);
        } catch (RuntimeException e) {
            check(false, name + ": " + e);
            return;
        }
        check(r.stack.isEmpty() && r.clips == 0, name + ": unbalanced drawing");
        for (int i = 0; i < r.boxes.size(); i++) {
            Rectangle2D b = r.boxes.get(i);
            check(b.getMinX() > 1 && b.getMaxX() < w - 1 && b.getMinY() > 0 && b.getMaxY() < h - 1, name + ": \"" + r.words.get(i) + "\" leaves the widget " + b);
            check(!r.words.get(i).contains("NaN") && !r.words.get(i).contains("null") && !r.words.get(i).contains("-1e"), name + ": \"" + r.words.get(i) + "\"");
            for (int j = 0; j < i; j++) {
                Rectangle2D c = r.boxes.get(j).createIntersection(b);
                check(c.getWidth() < 1.5 || c.getHeight() < 1.5, name + ": \"" + r.words.get(i) + "\" on \"" + r.words.get(j) + "\"");
            }
        }
    }

    /** True for "Shah A..." and "25 Shah A...". */
    static boolean cutName(String word, String city) {
        String w = word.substring(0, word.length() - 1).trim();
        for (int n = Math.min(w.length(), city.length() - 1); n > 0; n--) if (w.endsWith(city.substring(0, n)) && (n == w.length() || w.charAt(w.length() - n - 1) == ' ')) return true;
        return false;
    }

    static final String[] EVENTS = {"newyear", "lunar", "valentine", "eid", "spring", "easter", "summer", "catday", "national", "moonfest", "autumn", "thanks", "halloween", "diwali", "xmas", "xmaswarm", "winter"};

    static boolean wideOnly(int kind) { return kind == Cards.CLOCK_DAY || kind == Cards.CLOCK_SCHEDULE; }

    public static void main(String[] args) throws Exception {
        String[] skies = {"clear", "night", "rain", "stormnow", "snow", "cloudy", "fog", "partly"};
        String[] at = {"2026-11-15T00:20", "2026-11-15T05:50", "2026-11-15T09:40", "2026-11-15T12:12", "2026-11-15T17:20", "2026-11-15T22:58"};
        String[] opts = {"", "24", "f,mph", "nocats,24", "long", "xmas,f", "none"};
        int turn = 0;
        for (int kind : KINDS) for (int[] s : SIZES) {
            if (wideOnly(kind) && s[0] < 250) continue;
            for (String opt : opts) for (String sky : skies) {
                Glyphs.cats = !WidgetBoard.has(opt, "nocats");
                String t = at[turn++ % at.length];
                words(kind, s[0], s[1], WidgetBoard.data(sky, "light", t, opt, -1), sky + " " + t.substring(11) + " " + opt);
            }
        }
        // every holiday and season on every widget
        for (int kind : KINDS) for (int[] s : SIZES) {
            if (wideOnly(kind) && s[0] < 250) continue;
            for (String ev : EVENTS) for (int i = 0; i < 3; i++) {
                String sky = skies[turn++ % skies.length], t = at[turn % at.length], opt = "ev:" + ev + (i == 2 ? ",nocats" : i == 1 ? ",24" : "");
                Glyphs.cats = i != 2;
                words(kind, s[0], s[1], WidgetBoard.data(sky, "light", t, opt, -1), sky + " " + t.substring(11) + " " + opt);
            }
        }
        Glyphs.cats = true;
        // ordinary place names are shown whole wherever the widget has a place name
        for (String city : new String[]{"Shah Alam", "Kuala Lumpur", "San Francisco"}) for (int kind : KINDS) for (int[] s : new int[][]{{158, 158}, {190, 184}, {218, 200}, {158, 246}, {230, 200}, {248, 158}, {248, 220}, {250, 110}, {292, 140}, {338, 158}, {338, 246}, {380, 200}}) {
            if (wideOnly(kind) && s[0] < 250) continue;
            for (String opt : new String[]{"", "ev:xmas", "ev:halloween,24", "f"}) for (String sky : skies) for (String t : new String[]{"2026-11-15T12:12", "2026-11-15T20:15"}) {
                Cards.Data d = WidgetBoard.data(sky, "light", t, opt, -1);
                d.place.city = city;
                List<String> said = draw(kind, s[0], s[1], false, d).words;
                String how = Cards.title(kind) + " " + s[0] + "x" + s[1] + " " + sky + " " + t.substring(11) + " " + opt;
                for (String word : said) check(!word.endsWith("\u2026") || !cutName(word, city), how + ": the place is cut to \"" + word + "\"");
                if (kind == Cards.CLOCK_BIG || kind == Cards.CLOCK_SKY) check(said.contains(city), how + ": the clock does not say where");
            }
        }
        for (int[] s : new int[][]{{140, 56}, {158, 66}, {190, 60}, {248, 64}, {338, 64}, {600, 80}}) for (String sky : skies) for (String t : at)
            words(Cards.HEADSUP, s[0], s[1], WidgetBoard.data(sky, "light", t, "", -1), sky + " " + t.substring(11));
        for (int[] s : new int[][]{{40, 40}, {76, 86}, {140, 56}, {158, 66}, {76, 158}}) for (String sky : skies) for (String t : at)
            words(Cards.ICON, s[0], s[1], WidgetBoard.data(sky, "light", t, "", -1), sky + " " + t.substring(11));

        // numbers the forecast can lack
        for (int kind : KINDS) for (int[] s : SIZES) {
            if (wideOnly(kind) && s[0] < 250) continue;
            Cards.Data d = WidgetBoard.data("rain", "light", "2026-11-15T09:40", "", -1);
            Weather w = d.weather;
            for (Field f : Weather.class.getFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                if (f.getType() == double[].class) Arrays.fill((double[]) f.get(w), Double.NaN);
            }
            w.dSunrise = new long[w.dSunrise.length];
            w.dSunset = new long[w.dSunset.length];
            w.aqi = -1;
            d.recap = null;
            words(kind, s[0], s[1], d, "missing numbers");
        }

        // the unlock animation: no crash at any moment, few enough different pictures, and it ends where the still widget is
        for (int kind : KINDS) for (String sky : new String[]{"clear", "night", "rain", "snow"}) for (String t : new String[]{"2026-11-15T03:00", "2026-11-15T10:00", "2026-11-15T12:31", "2026-11-15T17:09"}) for (String opt : new String[]{"", "ev:" + EVENTS[turn++ % EVENTS.length]}) {
            Set<String> pictures = new HashSet<String>();
            Recorder last = null;
            for (int i = 0; i < Cards.PICTURES; i++) {
                last = draw(kind, 338, 158, false, WidgetBoard.data(sky, "light", t, opt, i * Cards.PICTURE_MS));
                pictures.add(last.all.toString());
                if (i + 1 == Cards.playFor(kind)) check(last.words.equals(draw(kind, 338, 158, false, WidgetBoard.data(sky, "light", t, opt, -1)).words), Cards.title(kind) + " " + sky + " " + t + " " + opt + ": ends on other words");
            }
            check(pictures.size() <= (kind == Cards.CLOCK_BIG ? 46 : 36), Cards.title(kind) + " " + sky + " " + t + " " + opt + ": " + pictures.size() + " different pictures");
        }
        // the clock starts on the old minute and ends on the new one
        check(draw(Cards.CLOCK_BIG, 338, 158, false, WidgetBoard.data("clear", "light", "2026-11-15T13:00", "", 0)).words.toString().startsWith("[1, 2, :, 5, 9"), "the clock starts at 12:59");
        check(draw(Cards.CLOCK_BIG, 338, 158, false, WidgetBoard.data("clear", "light", "2026-11-15T13:00", "", 3600)).words.toString().startsWith("[1, :, 0, 0"), "the clock ends at 1:00");
        boolean flip = false;
        for (int k : Variants.KIND) flip |= k == 17;
        check(!flip && !Arrays.asList(Variants.KEY).toString().contains("flip"), "the Flip clock is gone");
        System.out.println(bad == 0 ? "OK widgets (" + checks + " checks)" : bad + " bad of " + checks);
        if (bad > 0) System.exit(1);
    }
}
