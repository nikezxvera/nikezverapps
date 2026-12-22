package app.skypix.tools;

import app.skypix.core.Backoff;

/** When the "latest versions" request may go out again: 30 minutes after a success, 10 minutes after a failed try. */
public final class BackoffTest {
    private static int fail;

    private static void check(String name, boolean got, boolean want) {
        if (got != want) { System.out.println("FAIL " + name + ": got " + got + " want " + want); fail++; }
    }

    public static void main(String[] args) {
        long min = 60000L, now = 1800000000000L;
        check("never tried", Backoff.due(0, 0, now), true);
        check("failed 1 minute ago", Backoff.due(0, now - min, now), false);
        check("failed 11 minutes ago", Backoff.due(0, now - 11 * min, now), true);
        check("worked 5 minutes ago", Backoff.due(now - 5 * min, now - 5 * min, now), false);
        check("worked 31 minutes ago", Backoff.due(now - 31 * min, now - 31 * min, now), true);
        check("worked an hour ago, failed 2 minutes ago", Backoff.due(now - 60 * min, now - 2 * min, now), false);
        check("the clock was set back a day", Backoff.due(now + 24 * 60 * min, now + 24 * 60 * min, now), true);
        System.out.println(fail == 0 ? "BackoffTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
