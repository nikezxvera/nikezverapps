package app.skypix.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Keeps the "already shown" list small without ever forgetting a streak milestone. */
public final class SeenKeys {
    private SeenKeys() {}

    static final int KEEP_DAYS = 7, MAX_REST = 60;

    /** A trimmed copy: milestones stay for good, day keys stay for a week, and at most 60 of the rest (the newest by name). */
    public static Set<String> trim(Set<String> seen, long today) {
        Set<String> out = new HashSet<String>();
        List<String> rest = new ArrayList<String>();
        for (String k : seen) {
            if (k.startsWith("streak:milestone:")) out.add(k);
            else if (k.startsWith("commute:")) { if (recent(k, 1, today)) out.add(k); }
            else if (k.startsWith("streak:remind:")) { if (recent(k, 2, today)) out.add(k); }
            else rest.add(k);
        }
        // the number in a key is its hour or day, so the largest are the newest whatever the kind
        Collections.sort(rest, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) {
                double x = when(a), y = when(b);
                return x != y ? Double.compare(y, x) : b.compareTo(a);
            }
        });
        for (int i = 0; i < Math.min(MAX_REST, rest.size()); i++) out.add(rest.get(i));
        return out;
    }

    /** A key's time in days: hour keys (wet:, storm:, rain-soon:) count hours, the others count days. */
    private static double when(String k) {
        try {
            double v = Long.parseLong(k.substring(k.lastIndexOf(':') + 1));
            return v > 100000 ? v / 24.0 : v;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static boolean recent(String key, int part, long today) {
        try {
            return Long.parseLong(key.split(":")[part]) >= today - KEEP_DAYS;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
