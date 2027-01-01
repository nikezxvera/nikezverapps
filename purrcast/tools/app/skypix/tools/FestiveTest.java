package app.skypix.tools;

import app.skypix.core.Festive;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;

/** Runs every case in docs/festive-vectors.json through Festive.on, plus the switch rules and the copy. Usage: FestiveTest path/to/festive-vectors.json */
public final class FestiveTest {
    private static int fail, checks;

    private static void check(String name, String what, Object got, Object want) {
        checks++;
        if (!String.valueOf(got).equals(String.valueOf(want))) {
            System.out.println("FAIL " + name + ": " + what + " got " + got + " want " + want);
            fail++;
        }
    }

    /** An Info for any phase, built by reflection (the constructor is private to the class). */
    private static Festive.Info fake(Festive.Phase ph, String event) {
        try {
            java.lang.reflect.Constructor<Festive.Info> k = Festive.Info.class.getDeclaredConstructor(Festive.Phase.class, String.class, int.class, String.class, int.class);
            k.setAccessible(true);
            return k.newInstance(ph, event, 2, Festive.COUNTDOWN, 20);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] args) throws Exception {
        // Retired (owner, 2 Jan 2027): "Doom Claus should not be returning". Every date of the old 2026 windows is none now,
        // and the seasonal card comes from Occasion (OccasionTest).
        String text = new String(Files.readAllBytes(new File(args[0]).toPath()), StandardCharsets.UTF_8);
        JSONArray cases = new JSONObject(text).getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            String date = cases.getJSONObject(i).getString("date");
            String[] p = date.split("-");
            Festive.Info f = Festive.on(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
            check(date, "phase", f.phase.id(), "none");
            check(date, "active", Festive.active(f), false);
            check(date, "look", Festive.heroLook(f), -1);
        }
        check("vectors", "case count", cases.length(), 37);
        check("2027-12-18", "phase", Festive.on(2027, 12, 18).phase.id(), "none");
        check("null", "look", Festive.heroLook(null), -1);
        // no Doom in any word the class can still return, in any phase
        for (Festive.Phase ph : Festive.Phase.values()) {
            for (String ev : new String[]{null, "christmas", "doomsday"}) {
                Festive.Info i = fake(ph, ev);
                String all = Festive.cardLabel(i) + " " + Festive.caption(i) + " " + Festive.headline(i) + " " + Festive.sub(i, "31\u00b0 and partly cloudy");
                check(ph + "/" + ev, "no doom", all.toLowerCase().contains("doom"), false);
                check(ph + "/" + ev, "never the Doom looks", Festive.heroLook(i) == Festive.LOOK_CLAUS || Festive.heroLook(i) == Festive.LOOK_DOOM, false);
            }
        }
        // art names
        check("trio", "walk", Festive.trioMood("walk", false), "plain");
        check("trio", "day", Festive.trioMood("cry", true), "day");
        check("trio", "plain", Festive.trioMood("kiss", false), "kiss");

        System.out.println(fail == 0 ? "FestiveTest OK (" + checks + " checks)" : "FestiveTest FAILED: " + fail);
        if (fail != 0) System.exit(1);
    }
}
