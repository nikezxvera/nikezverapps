package app.skypix.core;

/**
 * The cat pushes old digits off the shelf, frame by frame: duck, glide behind the clock, pop up, stare, push, and home again
 * while the new digits drop in. Everything is a pure function of the time since it started, so a slow phone skips frames and
 * never lands in a wrong state. Distances are in card units (the card is 358 wide), times in milliseconds.
 */
public final class Shove {
    /** Centres of the five digits on a 358-unit card; the shelf ends at 300. */
    public static final float[] X = {186, 214, 234.5f, 255, 283};
    /** How far the cat ducks to be fully behind the shelf. */
    public static final float DUCK = 41;
    /** Started this long before the minute, the new digit lands just after it. */
    public static final int LEAD = 1900;
    private static final int FALL = 440, DROP = 200, SQUASH = 150, GAP = 60;

    public static final int FACE_OWN = 0, FACE_AWAKE = 1, FACE_STARE = 2, FACE_SMUG = 3;

    /** One frame. */
    public float catX, catY, armX;
    public boolean arm, home, landed, done, smug;
    public int face;
    public final float[] dx = new float[5], dy = new float[5], rot = new float[5], squash = new float[5], alpha = new float[5];

    public final int first;
    public final boolean cat, rage;
    private final float off, rest, spot, total;
    private final float tHide, tGlide, tUp, tStare, tArm, tPush, tEnd, tFallen, tNew;
    private final float[] fallAt = new float[5];

    /** {@code first} is the leftmost digit to go (all to its right go too), {@code off} how much wider than 358 the card is, {@code rest} the cat's resting height. */
    public Shove(int first, float off, float rest, boolean cat, boolean rage) {
        this.first = first;
        this.off = off;
        this.rest = rest;
        this.cat = cat;
        this.rage = rage;
        spot = X[first] + off - 102;
        total = 304 - X[first];
        float t = 0;
        tHide = t;
        if (cat) t += 150;
        tGlide = t;
        if (cat) t += 220 + Math.max(0, spot) * 1.8f;
        tUp = t;
        if (cat) t += 170;
        tStare = t + (cat ? 300 : 0);
        if (cat) t += 460;
        tArm = t;
        if (cat) t += 110;
        tPush = t;
        t += first == 4 ? 420 : 420 + total * 2.6f;
        tEnd = t;
        float last = tEnd;
        for (int k = first; k < 5; k++) {
            float e = Math.min(1, (303 - X[k]) / total);
            fallAt[k] = tPush + (tEnd - tPush) * (first == 4 ? e : inOutBack(e));
            last = Math.max(last, fallAt[k] + FALL);
        }
        tFallen = last;
        tNew = last + (rage ? 1000 : 0);
    }

    static float out(float k) { return 1 - (1 - k) * (1 - k) * (1 - k); }
    static float inOut(float k) { return k < .5f ? 2 * k * k : 1 - (2 - 2 * k) * (2 - 2 * k) / 2; }
    /** The time at which {@link #inOut} reaches {@code e}. */
    static float inOutBack(float e) { return (float) (e < .5f ? Math.sqrt(e / 2) : 1 - Math.sqrt(2 * (1 - e)) / 2); }
    private static float part(float t, float from, float ms) { return ms <= 0 ? (t >= from ? 1 : 0) : Math.max(0, Math.min(1, (t - from) / ms)); }

    /** When digit {@code k} starts to fall, for the puff of snow. */
    public float fallsAt(int k) { return fallAt[k]; }

    /** When the new digits start to drop in. */
    public float landsAt() { return tNew; }

    /** Moves to {@code t} ms after the start. {@code used} says which places hold a digit. */
    public void at(float t, boolean[] used) {
        done = false;
        landed = t >= tNew;
        arm = cat && t >= tArm && t < tFallen;
        home = false;
        smug = rage && t >= tFallen && t < tNew + 600;
        float e = first == 4 ? part(t, tPush, tEnd - tPush) : inOut(part(t, tPush, tEnd - tPush));
        // digits
        int n = 0;
        float down = tNew;
        for (int k = 0; k < 5; k++) {
            dx[k] = dy[k] = rot[k] = 0;
            squash[k] = alpha[k] = 1;
            if (k < first) continue;
            if (landed) {
                float from = tNew + (used[k] ? n++ : 0) * GAP, q = part(t, from, DROP);
                alpha[k] = t < from ? 0 : Math.min(1, q * 3);
                dy[k] = -46 * (1 - q * q);
                squash[k] = 1 - .13f * (float) Math.sin(Math.PI * part(t, from + DROP, SQUASH));
                down = Math.max(down, from + DROP + SQUASH);
            } else if (t < fallAt[k]) {
                dx[k] = total * e;
            } else {
                float q = part(t, fallAt[k], FALL);
                dx[k] = 303 - X[k] + 9 * q;
                dy[k] = 150 * q * q;
                rot[k] = 14 + 86 * q;
                if (q >= 1) alpha[k] = 0;
            }
        }
        if (!cat) {
            catX = 0;
            catY = rest;
            home = true;
            done = landed && t >= down;
            return;
        }
        // the cat
        float push = first < 4 ? total : 0, far = spot + push;
        float glide = 220 + Math.max(0, spot) * 1.8f, back = 200 + far * 1.6f;
        armX = X[first] + off - 32 + 14 * out(part(t, tArm, 110)) + total * e;
        catX = t < tUp ? spot * inOut(part(t, tGlide, glide)) : spot + push * e;
        catY = t < tGlide ? rest + (DUCK - rest) * sq(part(t, tHide, 150)) : t < tUp ? DUCK : DUCK * (1 - out(part(t, tUp, 170)));
        face = t < tUp ? FACE_OWN : t < tStare ? FACE_AWAKE : smug ? FACE_SMUG : FACE_STARE;
        if (!landed) return;
        float tHome = Math.max(down, tNew + 150 + back);
        catY = t < tHome ? DUCK * sq(part(t, tNew, 150)) : DUCK + (rest - DUCK) * out(part(t, tHome, 190));
        catX = t < tHome ? far * (1 - inOut(part(t, tNew + 150, back))) : 0;
        if (t >= tHome) { face = FACE_OWN; home = true; }
        done = t >= tHome + 190;
    }

    private static float sq(float k) { return k * k; }
}
