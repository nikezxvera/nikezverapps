package app.skypix.core;

/** When a background request may go out again. A clock that was set back counts as "never", so nothing can get stuck. */
public final class Backoff {
    private Backoff() {}

    static final long AFTER_SUCCESS_MS = 30L * 60 * 1000, AFTER_TRY_MS = 10L * 60 * 1000;

    /** True when the last good answer is over 30 minutes old and the last try (good or bad) is over 10 minutes old. */
    public static boolean due(long fetchedAt, long triedAt, long now) {
        return older(fetchedAt, now, AFTER_SUCCESS_MS) && older(triedAt, now, AFTER_TRY_MS);
    }

    private static boolean older(long at, long now, long ms) {
        return at <= 0 || at > now || now - at > ms;
    }
}
