package app.skypix.android;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/** The trio's motion in one place: quick, no bounce (only the falling digits on the sky card squash a little when they land), and nothing at all when Android's "Remove animations" is on. */
final class Motion {
    private Motion() {}

    static final int PRESS_IN = 90, PRESS_OUT = 120, SWITCH = 160, RISE = 200, STAGGER = 20, SKY = 240;
    static final Interpolator EASE = new PathInterpolator(.2f, .8f, .2f, 1f);

    static boolean off(Context c) {
        try {
            return android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Shrinks to 94% under the finger and comes straight back. */
    static void press(View v, boolean down) {
        v.animate().cancel();
        v.setAlpha(1f);
        v.setTranslationY(0f);
        v.animate().scaleX(down ? .94f : 1f).scaleY(down ? .94f : 1f).setStartDelay(0).setDuration(down ? PRESS_IN : PRESS_OUT)
                .setInterpolator(EASE).start();
    }

    /** Fades in while rising 6dp; {@code index} is its place in the row of the first five. */
    static void rise(View v, int index) {
        if (off(v.getContext())) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(v.getContext(), 6));
        v.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(index, 4) * STAGGER).setDuration(RISE).setInterpolator(EASE).start();
    }

    /** Shows a page and lets its first five blocks rise. The old page goes at once, so two pages are never drawn together. */
    static void page(View out, View in, ViewGroup column) {
        if (out != null && out != in) out.setVisibility(View.INVISIBLE);
        in.setVisibility(View.VISIBLE);
        int k = 0;
        for (int i = 0; i < column.getChildCount() && k < 5; i++) {
            View v = column.getChildAt(i);
            if (v.getVisibility() == View.VISIBLE) rise(v, k++);
        }
    }
}
