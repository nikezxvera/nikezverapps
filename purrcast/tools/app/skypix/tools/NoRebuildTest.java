package app.skypix.tools;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** The pages change in place. Emptying a whole page to draw it again is what made the app jump and lose its scroll. */
public final class NoRebuildTest {
    public static void main(String[] args) throws Exception {
        int fail = 0;
        File dir = new File("app/src/main/java/app/skypix/android");
        for (String f : new String[]{"MainActivity", "TodayPage", "PlacesPage", "SettingsPage", "StreakCard", "TabBar"}) {
            String s = new String(Files.readAllBytes(new File(dir, f + ".java").toPath()), StandardCharsets.UTF_8);
            int n = 0;
            for (String line : s.split("\n")) {
                if (!line.contains("removeAllViews")) continue;
                n++;
                // small boxes whose whole content really is something else now
                if (!line.contains("banners.") && !line.contains("festiveBox.") && !line.contains("host.")) { System.out.println("FAIL " + f + ": " + line.trim()); fail++; }
            }
            if (s.contains("void rebuild(")) { System.out.println("FAIL " + f + " has a rebuild()"); fail++; }
        }
        System.out.println(fail == 0 ? "NoRebuildTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
