package app.skypix.tools;

import app.skypix.core.Cards;
import app.skypix.core.Sky;
import app.skypix.core.Tabs;

/** Which page a widget opens, what Back does, and that white text reads on every sky colour. */
public final class TabsTest {
    private static int fail;

    private static void check(String name, Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) { System.out.println("FAIL " + name + ": got " + got + " want " + want); fail++; }
    }

    private static double lin(int c) { double v = c / 255.0; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); }

    private static double onWhite(int rgb) {
        double l = 0.2126 * lin((rgb >> 16) & 255) + 0.7152 * lin((rgb >> 8) & 255) + 0.0722 * lin(rgb & 255);
        return 1.05 / (l + 0.05);
    }

    public static void main(String[] args) {
        check("the Now widget opens Today", Tabs.forCard(Cards.NOW_WIDE), Tabs.TODAY);
        check("the forecast widget opens Today", Tabs.forCard(Cards.FORECAST), Tabs.TODAY);
        check("the place widget opens Places", Tabs.forCard(Cards.LOCATION), Tabs.PLACES);
        check("no widget opens Today", Tabs.forCard(-1), Tabs.TODAY);
        check("Back from Places", Tabs.back(Tabs.PLACES), Tabs.TODAY);
        check("Back from Settings", Tabs.back(Tabs.SETTINGS), Tabs.TODAY);
        check("Back from Today leaves", Tabs.back(Tabs.TODAY), -1);
        check("partly cloudy day", Integer.toHexString(Sky.color(2, true)), "ff114da8");
        check("rain", Integer.toHexString(Sky.color(63, true)), "ff2f5179");
        check("clear night", Integer.toHexString(Sky.color(0, false)), "ff1a2148");
        int[] codes = {0, 1, 2, 3, 45, 48, 51, 61, 65, 71, 75, 80, 85, 95, 99};
        for (int c : codes) for (int d = 0; d < 2; d++) {
            double r = onWhite(Sky.color(c, d == 1));
            if (r < 7) { System.out.printf("FAIL sky %d day=%d contrast %.2f%n", c, d, r); fail++; }
        }
        System.out.println(fail == 0 ? "TabsTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
