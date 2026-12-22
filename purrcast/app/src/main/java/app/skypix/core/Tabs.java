package app.skypix.core;

/** The three pages and how you move between them. */
public final class Tabs {
    private Tabs() {}

    public static final int TODAY = 0, PLACES = 1, SETTINGS = 2;
    public static final String[] NAMES = {"Today", "Places", "Settings"};

    /** The page that shows a widget's card. */
    public static int forCard(int kind) {
        return kind == Cards.LOCATION ? PLACES : TODAY;
    }

    /** Where Back goes from a page, or -1 to leave the app. */
    public static int back(int tab) {
        return tab == TODAY ? -1 : TODAY;
    }
}
