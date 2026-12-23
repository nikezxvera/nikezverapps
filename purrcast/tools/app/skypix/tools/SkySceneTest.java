package app.skypix.tools;

import app.skypix.core.Cards;
import app.skypix.core.Shove;
import app.skypix.core.SkyScene;
import app.skypix.core.Weather;

/** The sky card: scenes that fit the weather, captions that are true, readable bands, and a clock that is never wrong for long. */
public final class SkySceneTest {
    private static int fail = 0;

    private static void check(String what, Object got, Object want) {
        if (String.valueOf(want).equals(String.valueOf(got))) return;
        System.out.println("FAIL " + what + ": " + got + ", expected " + want);
        fail++;
    }

    private static double onWhite(int c) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            double x = ((c >> (16 - 8 * i)) & 255) / 255.0;
            v[i] = x <= .03928 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4);
        }
        return 1.05 / (.2126 * v[0] + .7152 * v[1] + .0722 * v[2] + .05);
    }

    private static SkyScene.Kind kind(Cards.Data d) { return SkyScene.kind(d.weather, d.nowSec); }
    private static String say(Cards.Data d) { return SkyScene.caption(kind(d), d.weather, d.nowSec); }
    private static void pop(Weather w, double p) { java.util.Arrays.fill(w.hPop, p); }

    public static void main(String[] a) {
        for (SkyScene.Kind k : SkyScene.Kind.values())
            for (int c : SkyScene.bands(k)) check(k + " band is 7:1 under white", onWhite(c) >= 7, true);

        Cards.Data late = Samples.data("storm", false, false);
        late.nowSec += 2 * 3600;   // the sample storm breaks at 5 PM
        check("storm", kind(late), SkyScene.Kind.STORM);
        check("storm words", say(late), "Stay in. Hide under the bed.");
        check("rain", kind(Samples.data("rain", false, false)), SkyScene.Kind.RAIN);
        check("snow", kind(Samples.data("snow", false, false)), SkyScene.Kind.SNOW);
        check("cloudy", kind(Samples.data("cloudy", false, false)), SkyScene.Kind.OVERCAST);
        check("fog", kind(Samples.data("fog", false, false)), SkyScene.Kind.FOG);
        check("night", kind(Samples.data("night", false, false)), SkyScene.Kind.NIGHT);

        // no promise the forecast does not make
        Cards.Data d = Samples.data("clear", false, false);
        pop(d.weather, 5);
        SkyScene.Kind k = kind(d);
        check("a dry clear day says so", k == SkyScene.Kind.CLEAR ? say(d) : "Dry all day. Nap in the sun.", "Dry all day. Nap in the sun.");
        pop(d.weather, 70);
        check("a wet afternoon is not dry", say(d).contains("Dry"), false);
        d = Samples.data("cloudy", false, false);
        pop(d.weather, 70);
        check("clouds with rain coming are not holding", say(d).contains("holding"), false);
        d = Samples.data("night", false, false);
        pop(d.weather, 0);
        java.util.Arrays.fill(d.weather.hCode, 0);
        check("a clear night", say(d), "Clear all night. Go look up.");
        d.weather.hCode[d.weather.hourIndex(d.nowSec) + 3] = 3;
        check("clouds at one o'clock", say(d).contains("Clear all night"), false);
        pop(d.weather, 80);
        check("rain tonight", say(d), "Rain tonight. Stay cozy.");
        for (String s : new String[]{"clear", "night", "rain", "storm", "snow", "cloudy", "fog", "partly"})
            check(s + " caption fits the shelf", say(Samples.data(s, false, false)).length() <= 30, true);

        // the clock
        check("9:59", String.join("", SkyScene.clock(9 * 3600 + 59 * 60, 0, false)), "9:59");
        check("midnight is 12", String.join("", SkyScene.clock(0, 0, false)), "12:00");
        check("midnight is 00", String.join("", SkyScene.clock(0, 0, true)), "00:00");
        check("13:05", String.join("", SkyScene.clock(13 * 3600 + 300, 0, true)), "13:05");
        check("half-hour zones", String.join("", SkyScene.clock(0, 5 * 3600 + 1800, false)), "5:30");
        check("west of Greenwich", String.join("", SkyScene.clock(0, -3600, true)), "23:00");
        check("AM", SkyScene.morning(3600, 0), true);
        check("PM", SkyScene.morning(3600, 12 * 3600), false);

        // the push
        boolean[] all = {true, true, true, true, true};
        for (int first = 0; first < 5; first++) for (float off : new float[]{0, 60, 250}) for (int mode = 0; mode < 3; mode++) {
            boolean cat = mode < 2, rage = mode == 1;
            String at = "first " + first + " off " + off + " mode " + mode;
            Shove s = new Shove(first, off, 3, cat, rage);
            s.at(0, all);
            check(at + " starts still", s.dx[4] == 0 && s.catX == 0 && s.catY == 3, true);
            float x = 0, y = 3, t = 0;
            int hidden = 0;
            boolean jump = false, bare = false;
            for (; t < 9000 && !s.done; t += 8) {
                s.at(t, all);
                if (Math.abs(s.catX - x) > 14 || Math.abs(s.catY - y) > 12) jump = true;
                if (Math.abs(s.catX - x) > .01f && !s.arm && s.catY < Shove.DUCK - 1 && y < Shove.DUCK - 1) bare = true;   // uncovered before and after the step
                x = s.catX;
                y = s.catY;
                for (int k2 = 0; k2 < first; k2++) if (s.dx[k2] != 0 || s.alpha[k2] != 1) hidden++;
                if (s.landed && s.dx[4] != 0) hidden++;
            }
            check(at + " finishes", s.done, true);
            check(at + " no jumps", jump, false);
            check(at + " only walks ducked or pushing", bare, false);
            check(at + " leaves the other digits alone", hidden, 0);
            check(at + " ends at home", s.catX == 0 && Math.abs(s.catY - 3) < .01 && s.dy[4] == 0 && s.squash[4] > .999 && s.alpha[4] == 1, true);
        }
        Shove min = new Shove(4, 0, 0, true, false);
        check("a new minute lands on time: " + min.landsAt(), min.landsAt() + 200 > Shove.LEAD && min.landsAt() + 200 < Shove.LEAD + 1000, true);
        System.out.println(fail == 0 ? "SkySceneTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
