package app.skypix.tools;

import app.skypix.core.SeenKeys;
import java.util.HashSet;
import java.util.Set;

/** The list of notifications already shown: milestones stay for good, old day keys go, the rest is capped. */
public final class SeenKeysTest {
    private static int fail;

    private static void check(String name, Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) { System.out.println("FAIL " + name + ": got " + got + " want " + want); fail++; }
    }

    public static void main(String[] args) {
        long today = 20809;
        Set<String> s = new HashSet<String>();
        s.add("streak:milestone:7");
        s.add("streak:milestone:14");
        s.add("commute:" + today + ":0");
        s.add("commute:" + (today - 7) + ":1");
        s.add("commute:" + (today - 8) + ":1");
        s.add("streak:remind:" + today);
        s.add("streak:remind:" + (today - 30));
        for (int i = 0; i < 90; i++) s.add("wet:" + (490000 + i));
        Set<String> t = SeenKeys.trim(s, today);
        check("milestone 7 stays", t.contains("streak:milestone:7"), true);
        check("milestone 14 stays", t.contains("streak:milestone:14"), true);
        check("today's commute stays", t.contains("commute:" + today + ":0"), true);
        check("a week old commute stays", t.contains("commute:" + (today - 7) + ":1"), true);
        check("an older commute goes", t.contains("commute:" + (today - 8) + ":1"), false);
        check("today's reminder stays", t.contains("streak:remind:" + today), true);
        check("an old reminder goes", t.contains("streak:remind:" + (today - 30)), false);
        int rest = 0;
        for (String k : t) if (k.startsWith("wet:")) rest++;
        check("the rest is capped", rest, 60);
        check("the newest are kept", t.contains("wet:490089") && !t.contains("wet:490000"), true);
        check("the set passed in is not changed", s.size(), 97);
        check("empty", SeenKeys.trim(new HashSet<String>(), today).size(), 0);
        Set<String> odd = new HashSet<String>();
        odd.add("commute:x:1");
        odd.add("streak:remind:");
        check("a broken day key does not crash and goes", SeenKeys.trim(odd, today).size(), 0);
        System.out.println(fail == 0 ? "SeenKeysTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
