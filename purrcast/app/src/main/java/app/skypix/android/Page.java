package app.skypix.android;

import android.view.View;
import android.view.ViewGroup;

import app.skypix.core.Cards;

/** One of the three pages. Built once, then only filled in: nothing is thrown away and drawn again. */
interface Page {
    View view();

    /** The column whose first five blocks rise when the page opens. */
    ViewGroup column();

    /** Shows this data in the views that are already there. */
    void bind(Cards.Data d);

    /** Once a minute while this page is on screen. */
    void tick(long now);

    /** The page came on screen, or left it (another page, another app). */
    void visible(boolean on);
}
