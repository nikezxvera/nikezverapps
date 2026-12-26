package app.skypix.android;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Place;
import app.skypix.core.SaveCode;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Every question and list of the app, all in the same bottom sheet. */
final class Sheets {
    private Sheets() {}

    interface Pick { void pick(int i); }

    // ---- time ----

    static String clock(Context c, int minuteOfDay) {
        int h = minuteOfDay / 60, m = minuteOfDay % 60;
        if (DateFormat.is24HourFormat(c)) return String.format(Locale.US, "%02d:%02d", h, m);
        return String.format(Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
    }

    /** Hour (and minute) with a minus and a plus each, and a big clock between them. */
    static void time(final MainActivity a, String title, int minuteOfDay, final boolean minutes, final Pick done) {
        final int[] now = {minuteOfDay};
        LinearLayout box = Kit.column(a);
        final TextView big = Kit.head(a, clock(a, now[0]), 44, Ui.onSurface(a));
        big.setGravity(Gravity.CENTER);
        big.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(big, Kit.lp(a, -1, -2, 4));
        stepper(a, box, "Hour", 60, now, big);
        if (minutes) stepper(a, box, "Minute", 5, now, big);
        final SheetView s = SheetView.open(a, title, box);
        box.addView(Kit.button(a, "Set the time", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.close();
                done.pick(now[0]);
            }
        }), Kit.lp(a, -1, -2, 16));
    }

    private static void stepper(final MainActivity a, LinearLayout box, String name, final int step, final int[] now, final TextView big) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Kit.body(a, name, 15, true, Ui.onSurface(a)), new LinearLayout.LayoutParams(0, -2, 1f));
        String low = name.toLowerCase(Locale.ENGLISH);
        for (final int dir : new int[]{-1, 1}) {
            TextView b = Kit.button(a, dir < 0 ? "\u2212" : "+", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (step == 60) now[0] = (now[0] + dir * 60 + 1440) % 1440;
                    else {
                        int h = now[0] / 60, m = now[0] % 60;
                        m = dir > 0 ? (m / step + 1) * step : ((m + step - 1) / step - 1) * step;   // lands on 0, 5, 10 ...
                        now[0] = h * 60 + (m + 60) % 60;
                    }
                    Kit.text(big, clock(a, now[0]));
                }
            });
            b.setTextSize(22);
            b.setContentDescription(dir < 0 ? "Earlier " + low : "Later " + low);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 52));
            p.leftMargin = Ui.dp(a, 12);
            row.addView(b, p);
        }
        box.addView(row, Kit.lp(a, -1, -2, 14));
    }

    // ---- a list to pick from ----

    static void choose(final MainActivity a, String title, String[] names, int current, final Pick done) {
        LinearLayout box = Kit.column(a);
        final SheetView s = SheetView.open(a, title, box);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            box.addView(SheetView.line(a, names[i], i == current ? "Chosen" : null, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    s.close();
                    done.pick(k);
                }
            }));
        }
    }

    /** Asks before something is taken away; the button says exactly what it does. */
    static void confirm(final MainActivity a, String title, String text, String yes, final Runnable go) {
        LinearLayout box = Kit.column(a);
        box.addView(SheetView.words(a, text));
        final SheetView s = SheetView.open(a, title, box);
        LinearLayout row = new LinearLayout(a);
        row.addView(Kit.button(a, "Keep it", false, new View.OnClickListener() { @Override public void onClick(View v) { s.close(); } }), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.leftMargin = Ui.dp(a, 12);
        row.addView(Kit.button(a, yes, true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.close();
                go.run();
            }
        }), p);
        box.addView(row, Kit.lp(a, -1, -2, 20));
    }

    // ---- text fields ----

    static EditText field(Context c, String text, String hint) {
        EditText e = new EditText(c);
        e.setText(text);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(Ui.onSurface(c));
        e.setHintTextColor(Ui.onSurfaceVar(c));
        e.setTypeface(Kit.face(c, false));
        e.setMinHeight(Ui.dp(c, 52));
        e.setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12));
        android.graphics.drawable.GradientDrawable d = Kit.round(c, Ui.bg(c), 20);
        d.setStroke(Math.max(1, Ui.dp(c, 1)), Ui.isDark(c) ? 0xFF8E8E98 : 0xFF70757C);
        e.setBackground(d);
        return e;
    }

    private static TextView label(Context c, String s, EditText field) {
        TextView t = Kit.body(c, s, 14, false, Ui.onSurfaceVar(c));
        field.setId(View.generateViewId());
        t.setLabelFor(field.getId());
        return t;
    }

    static void keyboard(final EditText e) {
        e.requestFocus();
        e.postDelayed(new Runnable() {
            @Override public void run() {
                InputMethodManager im = (InputMethodManager) e.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (im != null) im.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 260);
    }

    // ---- places ----

    /** Finds a town while you type; the first line saves the spot you are standing on. */
    static void addPlace(final MainActivity a) {
        final LinearLayout box = Kit.column(a);
        final EditText q = field(a, "", "Penang");
        q.setSingleLine(true);
        q.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        box.addView(label(a, "City or town", q));
        box.addView(q, Kit.lp(a, -1, -2, 6));
        final TextView note = Kit.body(a, "", 14, false, Ui.onSurfaceVar(a));
        note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        note.setMinHeight(Ui.dp(a, 24));
        box.addView(note, Kit.lp(a, -1, -2, 10));
        final LinearLayout found = Kit.column(a);
        box.addView(found);
        final SheetView s = SheetView.open(a, "Add a place", box);
        final Place here = Store.loadPlace(a);
        if (here != null) {
            found.addView(SheetView.line(a, "Save where I am", here.shortName(), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    s.close();
                    nameHere(a, here);
                }
            }));
        }
        final int[] turn = {0};
        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int i, int n, int m) { }
            @Override public void onTextChanged(CharSequence t, int i, int n, int m) { }
            @Override public void afterTextChanged(Editable e) {
                final String want = e.toString().trim();
                final int mine = ++turn[0];
                if (want.length() < 2) {
                    Kit.text(note, "");
                    return;
                }
                Kit.text(note, "Looking for " + want + "\u2026");
                q.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (mine == turn[0] && a.alive()) find(a, want, turn, mine, note, found, s);
                    }
                }, 300);
            }
        });
        keyboard(q);
    }

    private static void find(final MainActivity a, final String want, final int[] turn, final int mine, final TextView note, final LinearLayout found, final SheetView s) {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Place> hits = new ArrayList<Place>();
                boolean ok = true;
                try {
                    JSONObject o = new JSONObject(Net.get("https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=" + java.net.URLEncoder.encode(want, "UTF-8")));
                    JSONArray r = o.optJSONArray("results");
                    for (int i = 0; r != null && i < r.length(); i++) {
                        JSONObject x = r.getJSONObject(i);
                        Place p = new Place();
                        p.lat = x.getDouble("latitude");
                        p.lon = x.getDouble("longitude");
                        p.city = x.optString("name");
                        p.region = x.optString("admin1", "");
                        p.country = x.optString("country", "");
                        p.code = x.optString("country_code", "");
                        p.provider = "search";
                        hits.add(p);
                    }
                } catch (Throwable t) {
                    ok = false;
                    Diag.log("places", "search failed: " + t.getClass().getSimpleName());
                }
                final boolean fine = ok;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (mine != turn[0] || !a.alive()) return;   // you typed on
                        Kit.text(note, !fine ? "Couldn't search. Check your connection and type again." : hits.isEmpty() ? "No place with that name" : hits.size() == 1 ? "1 place" : hits.size() + " places");
                        if (hits.isEmpty()) return;
                        found.removeAllViews();
                        for (final Place p : hits) {
                            String where = p.region.length() > 0 && !p.region.equals(p.city) ? p.region + ", " + p.country : p.country;
                            found.addView(two(a, p.city, where, new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    s.close();
                                    a.placeAdded(Places.add(a.getApplicationContext(), p.city, p));
                                }
                            }));
                        }
                    }
                });
            }
        }, "purrcast-geocode").start();
    }

    /** A result with its region under it, so long names are never cut. */
    private static View two(Context c, String title, String sub, View.OnClickListener l) {
        LinearLayout box = Kit.column(c);
        Kit.Tap t = new Kit.Tap(c);
        t.setMinimumHeight(Ui.dp(c, 58));
        LinearLayout text = Kit.column(c);
        text.addView(Kit.body(c, title, 15, true, Ui.onSurface(c)));
        text.addView(Kit.mono(c, sub, 13, Ui.onSurfaceVar(c)), Kit.lp(c, -1, -2, 2));
        text.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        t.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        t.setOnClickListener(l);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        View hair = new View(c);
        hair.setBackgroundColor(Ui.divider(c));
        box.addView(hair, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(c, 1))));
        return box;
    }

    private static void nameHere(final MainActivity a, final Place here) {
        LinearLayout box = Kit.column(a);
        final EditText e = field(a, "Home", "Home");
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        box.addView(label(a, "Name this spot, like Home or Work", e));
        box.addView(e, Kit.lp(a, -1, -2, 6));
        final SheetView s = SheetView.open(a, "Save where I am", box);
        box.addView(Kit.button(a, "Save this place", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Place copy = Place.fromJson(here.toJson().toString());
                String name = e.getText().toString();
                s.close();
                if (copy != null) a.placeAdded(Places.add(a.getApplicationContext(), name, copy));
            }
        }), Kit.lp(a, -1, -2, 16));
        keyboard(e);
    }

    // ---- progress ----

    static void save(final MainActivity a) {
        final String code = Store.progressCode(a);
        final LinearLayout box = Kit.column(a);
        box.addView(SheetView.words(a, "Paste this code on a new phone and your streak comes back. Nothing ever goes down."));
        // break the long code between its groups, never inside one (copy and share use the code itself)
        int cut = code.length() > 24 ? code.indexOf('-', code.length() / 2) + 1 : 0;
        TextView t = Kit.mono(a, cut > 0 ? code.substring(0, cut) + "\n" + code.substring(cut) : code, code.length() > 24 ? 18 : 22, Ui.violet(a));
        t.setTypeface(android.graphics.Typeface.MONOSPACE);   // a code is copied by eye: every letter the same width
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(code);
        t.setLineSpacing(0, 1.3f);
        t.setBackground(Kit.round(a, Ui.bg(a), 20));
        int p = Ui.dp(a, 18);
        t.setPadding(p, p, p, p);
        box.addView(t, Kit.lp(a, -1, -2, 16));
        final SheetView s = SheetView.open(a, "Keep your streak safe", box);
        final String day = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
        View.OnClickListener[] go = {
                new View.OnClickListener() { @Override public void onClick(View v) { ProgressShare.copy(a, code); } },
                new View.OnClickListener() { @Override public void onClick(View v) { ProgressShare.shareText(a, "Purrcast progress code:\n" + code); } },
                new View.OnClickListener() { @Override public void onClick(View v) { ProgressShare.saveCard(a, code); } },
                new View.OnClickListener() { @Override public void onClick(View v) { ProgressShare.addCalendar(a, code); } },
                new View.OnClickListener() { @Override public void onClick(View v) { a.saveFile(MainActivity.REQ_SAVE_TXT, "Purrcast progress code\n" + code + "\n", "purrcast-progress-" + day + ".txt", "text/plain"); } },
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            a.saveFile(MainActivity.REQ_SAVE_JSON, Store.backupJson(a), "purrcast-backup-" + day + ".json", "application/json");
                        } catch (Throwable e) {
                            ProgressShare.toast(a, "Couldn't make the backup file.");
                        }
                    }
                }};
        String[] names = {"Copy the code", "Share to notes or chat", "Save a screenshot card", "Add to calendar", "Save as a text file", "Full backup, with places and settings"};
        for (int i = 0; i < names.length; i++) {
            if (i == 2 && Build.VERSION.SDK_INT < 29) continue;
            final View.OnClickListener act = go[i];
            box.addView(SheetView.line(a, names[i], null, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    s.close();
                    act.onClick(v);
                }
            }), Kit.lp(a, -1, -2, i == 0 ? 8 : 0));
        }
    }

    static void restore(final MainActivity a) {
        LinearLayout box = Kit.column(a);
        String clip = "";
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(a);
                if (t != null && t.length() < 5000 && SaveCode.decode(t.toString(), SaveCode.PRC).kind == SaveCode.OK) clip = t.toString();
            }
        } catch (Throwable ignored) {
        }
        final EditText e = field(a, clip, "PRC1-XXXX-XXXX-\u2026");
        e.setMinLines(3);
        e.setGravity(Gravity.TOP);
        e.setTypeface(android.graphics.Typeface.MONOSPACE);
        box.addView(label(a, "Paste your code", e));
        box.addView(e, Kit.lp(a, -1, -2, 6));
        final TextView wrong = Kit.body(a, "", 14, true, Ui.isDark(a) ? 0xFFFF9E9E : 0xFFA11212);
        wrong.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        wrong.setVisibility(View.GONE);
        box.addView(wrong, Kit.lp(a, -1, -2, 8));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int i, int n, int m) { }
            @Override public void onTextChanged(CharSequence t, int i, int n, int m) { }
            @Override public void afterTextChanged(Editable t) { Kit.show(wrong, false); }
        });
        final SheetView s = SheetView.open(a, "Restore progress", box);
        box.addView(Kit.button(a, "Restore from this code", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    String msg = ProgressShare.restoreFromText(a, e.getText().toString());
                    s.close();
                    ProgressShare.toast(a, msg);
                    a.refill();
                } catch (IllegalArgumentException x) {
                    Kit.text(wrong, x.getMessage());
                    Kit.show(wrong, true);
                }
            }
        }), Kit.lp(a, -1, -2, 16));
        final boolean[] with = {false};
        box.addView(new Kit.SwitchRow(a, "Also bring back my settings", "Only for a backup file", new Kit.Flag() {
            @Override boolean on() { return with[0]; }
            @Override void set(boolean v) { with[0] = v; }
        }), Kit.lp(a, -1, -2, 12));
        box.addView(Kit.button(a, "Open a backup file", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.close();
                a.openBackup(with[0]);
            }
        }), Kit.lp(a, -1, -2, 4));
    }

    // ---- the Cat Club ----

    /** The streak in numbers, the last seven days, and how all of it works. */
    static void catClub(final MainActivity a) {
        LinearLayout box = Kit.column(a);
        int best = Store.bestStreak(a);
        String shield = Store.shieldLine(a);
        box.addView(Kit.head(a, Store.streak(a) + " day streak", 18, Ui.violet(a)));
        box.addView(Kit.mono(a, "Best " + best + (best == 1 ? " day" : " days") + (shield.length() > 0 ? " \u00b7 " + shield : ""), 13, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 4));
        LinearLayout week = new LinearLayout(a);
        week.setGravity(Gravity.CENTER);
        long mask = Store.streakMask(a), today = Store.dayNumber();
        String[] full = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        StringBuilder said = new StringBuilder("Visits this week: ");
        for (int back = 6; back >= 0; back--) {
            boolean on = ((mask >>> back) & 1L) != 0;
            int dow = (int) Math.floorMod(today - back + 3, 7L);   // day 0 was a Thursday
            LinearLayout c = Kit.column(a);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            View dot = new View(a);
            android.graphics.drawable.GradientDrawable d = Kit.round(a, on ? Ui.violet(a) : Ui.isDark(a) ? 0xFF2A2438 : 0xFFE6DEF5, 8);
            dot.setBackground(d);
            c.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
            c.addView(Kit.mono(a, full[dow].substring(0, 1), 13, back == 0 ? Ui.onSurface(a) : Ui.onSurfaceVar(a)), Kit.lp(a, -2, -2, 6));
            week.addView(c, new LinearLayout.LayoutParams(0, -2, 1f));
            if (on) said.append(full[dow]).append(", ");
        }
        week.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        week.setContentDescription(said);
        box.addView(week, Kit.lp(a, -1, -2, 18));
        String[][] parts = {
                {"Streak", "Opening Purrcast counts as your visit for the day. Visit on consecutive days and the streak grows. Miss a whole day and it starts again at 1; your best streak is kept."},
                {"The cat on your streak card", "1 to 2 days: a cloud cat. 3 days: a partly sunny cat. 7 days: a sunny cat. 14 days and up: a cat in sunglasses. You also get a cheer at 3, 7, 14, 30 and 100 days."},
                {"The Cat Club", "Purrcast, Zamoled and Maps and Cats share one streak: opening any of them keeps it going, and the highest number wins. Nothing is uploaded; the apps only read each other's counts on your phone."},
                {"The streak shield", "Install all three apps and your streak gets a shield. If you miss up to 7 days it saves your streak once, then it recharges after 7 days in a row. It works only while all three are installed."},
                {"Rewards", "Every 10 days of streak earns a special wallpaper in Zamoled. A button appears on Today when one is ready; tap it and Zamoled opens it, ready to save. Your best streak counts, so a missed day never takes a reward away."},
                {"Seasons and events", "Your widgets dress up for the holidays and seasons of the place they show. The date, the country and how far it is from the equator decide, all on your phone. Dates that follow the moon, like Eid, can be a day off where you are. To keep the widgets plain, turn off Seasonal look in Settings."},
                {"Festive weeks, 4 Dec to 3 Jan", "Only your phone's date decides, nothing is downloaded. From 4 Dec the hero cat wears a Doom Claus look and a festive card shows on Today, with snow. Doomsday Week (14 to 20 Dec) goes teal and iron, with a countdown to Friday 18 and no snow. Christmas Week (21 to 27 Dec) brings a Santa-hat hero cat, a countdown to Friday 25, and your weather cat together with Santa cat. The hero cat only shows once all three apps are installed. Settings has a switch for each part."}};
        for (String[] p : parts) {
            box.addView(Kit.head(a, p[0], 17, Ui.primary(a)), Kit.lp(a, -1, -2, 22));
            box.addView(SheetView.words(a, p[1]), Kit.lp(a, -1, -2, 6));
        }
        SheetView.open(a, "Cat Club", box);
    }

    // ---- widgets ----

    static void addWidgets(final MainActivity a) {
        final android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        boolean pin = m.isRequestPinAppWidgetSupported();
        LinearLayout box = Kit.column(a);
        if (!pin) box.addView(SheetView.words(a, "Touch and hold your home screen, tap Widgets, and look for Purrcast."));
        for (int v = 0; v < app.skypix.core.Variants.COUNT; v++) {
            if (app.skypix.core.Variants.LEGACY[v]) continue;   // sized widgets from older versions stay on home screens but aren't offered any more
            final int variant = v;
            String title = app.skypix.core.Variants.TITLE[v];
            LinearLayout one = Kit.column(a);
            int res = a.getResources().getIdentifier("preview_" + app.skypix.core.Variants.KEY[v], "drawable", a.getPackageName());
            if (res != 0) {
                android.widget.ImageView img = new android.widget.ImageView(a);
                img.setImageResource(res);
                img.setAdjustViewBounds(true);
                img.setMaxHeight(Ui.dp(a, 150));
                img.setScaleType(android.widget.ImageView.ScaleType.FIT_START);
                img.setContentDescription(title + " widget preview");
                one.addView(img, new LinearLayout.LayoutParams(-2, -2));
            }
            LinearLayout line = new LinearLayout(a);
            line.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout text = Kit.column(a);
            text.addView(Kit.body(a, title, 15, true, Ui.onSurface(a)));
            text.addView(Kit.body(a, app.skypix.core.Variants.BLURB[v], 14, false, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 2));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            p.rightMargin = Ui.dp(a, 12);
            line.addView(text, p);
            if (pin) {
                TextView add = Kit.button(a, "Add", true, new View.OnClickListener() {
                    @Override public void onClick(View x) { m.requestPinAppWidget(new android.content.ComponentName(a, Widgets.ALL[variant]), null, null); }
                });
                add.setContentDescription("Add the " + title + " widget");
                line.addView(add);
            }
            one.addView(line, Kit.lp(a, -1, -2, 10));
            box.addView(one, Kit.lp(a, -1, -2, v == 0 ? 0 : 22));
        }
        SheetView.open(a, "Add widgets", box);
    }

    /** Every resizable widget on the home screen: {id, variant}. Works with any launcher. */
    static List<int[]> placed(Context c) {
        List<int[]> out = new ArrayList<int[]>();
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(c);
        for (int v = 0; v < Widgets.ALL.length; v++) {
            if (app.skypix.core.Variants.LEGACY[v]) continue;
            try {
                for (int id : m.getAppWidgetIds(new android.content.ComponentName(c, Widgets.ALL[v]))) out.add(new int[]{id, v});
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    static void yourWidgets(final MainActivity a) {
        LinearLayout box = Kit.column(a);
        final SheetView s = SheetView.open(a, "Your widgets", box);
        String[] bg = {"Solid", "Glass", "Clear"};
        for (final int[] w : placed(a)) {
            Places.Saved p = Places.get(a, Places.widgetPlace(a, w[0]));
            box.addView(two(a, app.skypix.core.Variants.TITLE[w[1]], bg[Math.max(0, Math.min(2, Places.effectiveBg(a, w[0])))] + ", " + (p == null ? "where I am" : p.name), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    s.close();
                    a.startActivity(new Intent(a, PlaceConfigActivity.class).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, w[0]));
                }
            }));
        }
    }

    static void notices(MainActivity a) {
        SheetView.open(a, "Open-source notices", SheetView.words(a, "Cat emoji: Noto Emoji, \u00a9 Google, Apache-2.0 (via svgmoji, MIT).\nWeather and air quality: Open-Meteo.com, CC BY 4.0.\nPlace names: \u00a9 OpenStreetMap contributors, ODbL.\nFonts: Anybody, \u00a9 The Anybody Project Authors, and Recursive, \u00a9 The Recursive Project Authors, SIL Open Font License 1.1.\n\nThe full list is in NOTICE.md at " + Links.REPO.substring(8) + "."));
    }
}
