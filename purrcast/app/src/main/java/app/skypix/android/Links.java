package app.skypix.android;

import java.io.IOException;

/** Where the project lives. The new address is tried first; the old one stays as the fallback while GitHub forwards it. */
final class Links {
    private Links() {}

    private static final String[] REPOS = {"nikezxvera/nikezverapps", "VK-VfX/nikezverapps"};

    static final String REPO = "https://github.com/" + REPOS[0];
    static final String SOURCE = REPO + "/tree/main/purrcast";
    static final String RELEASES = REPO + "/releases";

    interface Address { String of(String repo); }

    /** The text at the first address that answers. */
    static String get(Address a) throws IOException {
        IOException first = null;
        for (String r : REPOS) {
            try {
                return Net.get(a.of(r));
            } catch (IOException e) {
                if (first == null) first = e;
                if (Thread.currentThread().isInterrupted()) break;
            }
        }
        throw first;
    }

    /** A file on main, e.g. {@code purrcast/dist/update.json}. */
    static String raw(final String path) throws IOException {
        return get(new Address() {
            @Override public String of(String repo) { return "https://raw.githubusercontent.com/" + repo + "/main/" + path; }
        });
    }

    /** One page of releases, newest first. */
    static String releases(final int page) throws IOException {
        return get(new Address() {
            @Override public String of(String repo) { return "https://api.github.com/repos/" + repo + "/releases?per_page=100&page=" + page; }
        });
    }
}
