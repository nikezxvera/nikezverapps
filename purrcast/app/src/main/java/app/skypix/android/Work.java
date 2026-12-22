package app.skypix.android;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.util.HashMap;

/** One background thread for the small jobs that used to run while the screen was being drawn. */
final class Work {
    private Work() {}

    private static Handler bg;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final HashMap<String, Runnable> WAITING = new HashMap<String, Runnable>();

    private static synchronized Handler handler() {
        if (bg == null) {
            HandlerThread t = new HandlerThread("purrcast-work", android.os.Process.THREAD_PRIORITY_BACKGROUND);
            t.start();
            bg = new Handler(t.getLooper());
        }
        return bg;
    }

    private static Runnable guarded(final Runnable r) {
        return new Runnable() {
            @Override public void run() {
                try {
                    r.run();
                } catch (Throwable t) {
                    Ui.report("background work", t);
                }
            }
        };
    }

    /** Runs off the main thread, in order. */
    static void run(Runnable r) { handler().post(guarded(r)); }

    static void main(Runnable r) { MAIN.post(r); }

    /** Runs once, {@code ms} after the last call with this key, so ten quick taps are one job. */
    static void debounce(final String key, long ms, final Runnable r) {
        Runnable job = new Runnable() {
            @Override public void run() {
                synchronized (WAITING) { if (WAITING.get(key) == this) WAITING.remove(key); }
                guarded(r).run();
            }
        };
        synchronized (WAITING) {
            Runnable old = WAITING.put(key, job);
            if (old != null) handler().removeCallbacks(old);
        }
        handler().postDelayed(job, ms);
    }
}
