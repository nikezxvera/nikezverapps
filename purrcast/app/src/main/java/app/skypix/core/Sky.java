package app.skypix.core;

/** One flat sky colour per kind of weather, dark enough for white text (7:1 or better), and the scene drawn on it. */
public final class Sky {
    private Sky() {}

    public static final int SUN = 0, RAIN = 1, NIGHT = 2, CLOUD = 3, SNOW = 4;

    public static int color(int code, boolean day) {
        if (Wmo.isStorm(code)) return 0xFF3B3A66;
        if (Wmo.isSnow(code)) return 0xFF46597A;
        if (Wmo.isWet(code)) return 0xFF2F5179;
        if (!day) return 0xFF1A2148;
        if (code == 45 || code == 48) return 0xFF4A5564;
        if (code == 3) return 0xFF3F5473;
        return 0xFF114DA8;
    }

    public static int scene(int code, boolean day) {
        if (Wmo.isSnow(code)) return SNOW;
        if (Wmo.isWet(code)) return RAIN;
        if (!day) return NIGHT;
        return code == 3 || code == 45 || code == 48 ? CLOUD : SUN;
    }
}
