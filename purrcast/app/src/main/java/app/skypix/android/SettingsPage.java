package app.skypix.android;

import android.content.Context;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.weather.R;

import java.util.ArrayList;
import java.util.List;

/** Units, cats, alerts and the commute first; then saving your streak, widgets, festive looks and everything about the app. */
final class SettingsPage implements Page {
    private final MainActivity a;
    private final ScrollView scroll;
    private final LinearLayout col;
    private final List<Kit.Group> groups = new ArrayList<Kit.Group>();
    private final Kit.Segments units;
    private final TextView region, error;
    /** Counting widgets asks Android, so it happens in the background and lands here. */
    private int widgets, placed;

    SettingsPage(final MainActivity a) {
        this.a = a;
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        col = Kit.column(a);
        col.setPadding(Ui.dp(a, 16), Ui.dp(a, 24), Ui.dp(a, 16), Ui.dp(a, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        TextView h = Kit.head(a, "Settings", 26, Ui.onSurface(a));
        if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        col.addView(h, Kit.lp(a, -1, -2, 0));

        LinearLayout u = Kit.card(a, Ui.container(a), 20, 18, 20, 18);
        u.addView(Kit.body(a, "Units", 15, true, Ui.onSurface(a)));
        u.addView(Kit.body(a, "Temperature, wind and pressure", 14, false, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 2));
        units = new Kit.Segments(a, new String[]{"\u00b0C, km/h", "\u00b0F, mph"}, new Kit.Segments.Picked() {
            @Override public void pick(int i) {
                Store.setTempPref(a, i == 0 ? "c" : "f");
                changed();
            }
        });
        u.addView(units, Kit.lp(a, -1, -2, 12));
        region = Kit.body(a, "Use my phone's region", 14, true, Ui.primary(a));
        region.setGravity(Gravity.CENTER);
        region.setMinHeight(Ui.dp(a, 48));
        region.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Store.setTempPref(a, "auto");
                changed();
                refresh(true);
            }
        });
        u.addView(region, Kit.lp(a, -1, -2, 4));
        col.addView(u, Kit.lp(a, -1, -2, 16));

        cats();
        alerts();
        commute();
        progress();
        widgets();
        festive();
        location();
        updates();
        trio();
        about();

        col.addView(foot("Weather and air quality: Open-Meteo.com (CC BY 4.0). Place names: \u00a9 OpenStreetMap contributors. Cat emoji: Google Noto Emoji (Apache 2.0). Fonts: Anybody and Recursive (SIL OFL 1.1).\n\nNo accounts, no analytics, no Google services. We collect nothing: your location is sent to Open-Meteo only to get your forecast.\n\nAlerts are nudges made from the forecast, not official warnings. In an emergency follow your local authorities."), Kit.lp(a, -1, -2, 24));
        error = foot("");
        error.setTextColor(Ui.isDark(a) ? 0xFFFF9E9E : 0xFFA11212);
        error.setTextIsSelectable(true);
        col.addView(error, Kit.lp(a, -1, -2, 14));
    }

    private TextView foot(String s) {
        TextView t = Kit.body(a, s, 13, false, Ui.onSurfaceVar(a));
        t.setLineSpacing(0, 1.25f);
        t.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
        return t;
    }

    private Kit.Group group(String title) {
        Kit.Group g = new Kit.Group(a, title);
        groups.add(g);
        col.addView(g, Kit.lp(a, -1, -2, 12));
        return g;
    }

    /** A setting that changes what widgets or pages show. */
    private void changed() {
        Store.applyHero(a);
        WidgetUpdater.updateSoon(a);
        a.dirty();
        refresh(false);
    }

    /** A setting that changes when things are sent. */
    private void timing(boolean on) {
        final Context app = a.getApplicationContext();
        Work.debounce("jobs", 200, new Runnable() { @Override public void run() { Jobs.sync(app); } });
        if (on) a.askNotifications();
        refresh(false);
    }

    private void cats() {
        group("Cats").flag("Cat icons", "A different mood for every sky", new Kit.Flag() {
            @Override boolean on() { return Store.cats(a); }
            @Override void set(boolean v) {
                Store.setCats(a, v);
                app.skypix.core.Glyphs.cats = v;
                changed();
            }
        }).flag("Show hero cat", "On your streak card", new Kit.Flag() {
            @Override boolean on() { return Store.heroOn(a); }
            @Override void set(boolean v) { Store.setHeroOn(a, v); changed(); }
            @Override String sub() { return Trio.allInstalled(a) ? "On your streak card" : "Needs Zamoled and Maps and Cats on this phone too"; }
        });
    }

    private void alerts() {
        group("Alerts").flag("Weather alerts", "Floods, storms, heat, UV and wind", new Kit.Flag() {
            @Override boolean on() { return Store.alerts(a); }
            @Override void set(boolean v) { Store.setAlerts(a, v); timing(v); }
        }).flag("Cat weather news", "A bulletin from the cats every 2 hours", new Kit.Flag() {
            @Override boolean on() { return Store.hourly(a); }
            @Override void set(boolean v) { Store.setHourly(a, v); timing(v); }
        }).flag("Morning briefing", "What to carry, once each morning", new Kit.Flag() {
            @Override boolean on() { return Store.morning(a); }
            @Override void set(boolean v) { Store.setMorning(a, v); timing(v); }
        }).act("Briefing time", "Tap to change it", new Kit.Act() {
            @Override void run() {
                Sheets.time(a, "Briefing time", Store.morningHour(a) * 60, false, new Sheets.Pick() {
                    @Override public void pick(int m) { Store.setMorningHour(a, m / 60); timing(false); }
                });
            }
            @Override String button() { return Sheets.clock(a, Store.morningHour(a) * 60); }
            @Override boolean shown() { return Store.morning(a); }
        }).flag("Quiet hours", "No cat news while you sleep", new Kit.Flag() {
            @Override boolean on() { return Store.quiet(a); }
            @Override void set(boolean v) { Store.setQuiet(a, v); refresh(false); }
        }).act("Quiet from", "Tap to change it", quiet(true)).act("Quiet until", "Tap to change it", quiet(false));
    }

    private Kit.Act quiet(final boolean start) {
        return new Kit.Act() {
            @Override void run() {
                Sheets.time(a, start ? "Quiet from" : "Quiet until", (start ? Store.quietStart(a) : Store.quietEnd(a)) * 60, false, new Sheets.Pick() {
                    @Override public void pick(int m) {
                        Store.setQuietHours(a, start ? m / 60 : Store.quietStart(a), start ? Store.quietEnd(a) : m / 60);
                        refresh(false);
                    }
                });
            }
            @Override String button() { return Sheets.clock(a, (start ? Store.quietStart(a) : Store.quietEnd(a)) * 60); }
            @Override boolean shown() { return Store.quiet(a); }
        };
    }

    // One switch per trip. Both off is the same as the whole check being off, which is how it was saved before.
    private boolean trip(boolean out) { return Store.commute(a) && (out ? Store.commuteOutOn(a) : Store.commuteBackOn(a)); }

    private void setTrip(boolean out, boolean v) {
        boolean o = out ? v : trip(true), b = out ? trip(false) : v;
        Store.setCommuteSlots(a, o, b);
        Store.setCommute(a, o || b);
        timing(v);
    }

    private Kit.Flag tripFlag(final boolean out) {
        return new Kit.Flag() {
            @Override boolean on() { return trip(out); }
            @Override void set(boolean v) { setTrip(out, v); }
            @Override String title() { return (out ? "Leave for work, " : "Head home, ") + Sheets.clock(a, out ? Store.commuteOut(a) : Store.commuteBack(a)); }
            @Override String sub() { return trip(out) ? "A heads-up if rain meets your trip" : "Off until you switch it on"; }
        };
    }

    private Kit.Act tripTime(final boolean out) {
        return new Kit.Act() {
            @Override void run() {
                Sheets.time(a, out ? "Leave for work" : "Head home", out ? Store.commuteOut(a) : Store.commuteBack(a), true, new Sheets.Pick() {
                    @Override public void pick(int m) {
                        Store.setCommuteTimes(a, out ? m : Store.commuteOut(a), out ? Store.commuteBack(a) : m);
                        timing(false);
                    }
                });
            }
            @Override String button() { return Sheets.clock(a, out ? Store.commuteOut(a) : Store.commuteBack(a)); }
            @Override boolean shown() { return trip(out); }
        };
    }

    private void commute() {
        final int[] steps = {20, 30, 40, 60, 90};
        group("Commute rain check").flag("Leave for work", "A heads-up if rain meets your trip", tripFlag(true))
                .flag("Head home", "Off until you switch it on", tripFlag(false))
                .act("Time you leave", "Tap to change it", tripTime(true))
                .act("Time you head home", "Tap to change it", tripTime(false))
                .act("Trip length", "How long you are on the way", new Kit.Act() {
                    @Override void run() {
                        String[] names = new String[steps.length];
                        int at = -1;
                        for (int i = 0; i < steps.length; i++) {
                            names[i] = steps[i] + " min";
                            if (steps[i] == Store.commuteTrip(a)) at = i;
                        }
                        Sheets.choose(a, "Trip length", names, at, new Sheets.Pick() {
                            @Override public void pick(int i) { Store.setCommuteTrip(a, steps[i]); timing(false); }
                        });
                    }
                    @Override String button() { return Store.commuteTrip(a) + " min"; }
                    @Override boolean shown() { return Store.commute(a); }
                })
                .flag("Weekdays only", "Quiet on Saturday and Sunday", new Kit.Flag() {
                    @Override boolean on() { return Store.commuteWeekdays(a); }
                    @Override void set(boolean v) { Store.setCommuteWeekdays(a, v); timing(false); }
                    @Override boolean shown() { return Store.commute(a); }
                });
    }

    private void progress() {
        for (final boolean save : new boolean[]{true, false}) {
            Kit.Tap t = new Kit.Tap(a);
            t.setBackground(Kit.round(a, Ui.container(a), 28));
            t.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 18));
            Kit.GlyphView cat = new Kit.GlyphView(a);
            cat.setArt(save ? "hero_grin_0" : "smile");
            t.addView(cat, new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
            LinearLayout text = Kit.column(a);
            text.addView(Kit.body(a, save ? "Save my progress" : "Restore progress", 15, true, Ui.onSurface(a)));
            text.addView(Kit.body(a, save ? "A short code for your streak" : "Paste a code or open a backup file", 14, false, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 2));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            p.leftMargin = Ui.dp(a, 16);
            t.addView(text, p);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (save) Sheets.save(a); else Sheets.restore(a); }
            });
            col.addView(t, Kit.lp(a, -1, -2, 12));
        }
    }

    private void widgets() {
        final String[] bg = {"Solid", "Glass", "Clear"};
        Kit.Group g = group("Widgets").act("Add widgets", "See them all and put one on your home screen", new Kit.Act() {
            @Override void run() { Sheets.addWidgets(a); }
            @Override String button() { return "See all"; }
        }).act("Your widgets", "", new Kit.Act() {
            @Override void run() { Sheets.yourWidgets(a); }
            @Override String sub() { return placed == 1 ? "1 on your home screen" : placed + " on your home screen"; }
            @Override String button() { return "Change"; }
            @Override boolean shown() { return placed > 0; }
        }).act("Background for new widgets", "Touch and hold a widget to change just that one", new Kit.Act() {
            @Override void run() {
                Sheets.choose(a, "Background for new widgets", new String[]{"Solid, a full card", "Glass, the wallpaper shines through", "Clear, no card at all"}, Store.bgMode(a), new Sheets.Pick() {
                    @Override public void pick(int i) { Store.setBgMode(a, i); changed(); }
                });
            }
            @Override String button() { return bg[Math.max(0, Math.min(2, Store.bgMode(a)))]; }
        });
        if (Build.VERSION.SDK_INT >= 31) {
            g.act("Colours", "The trio's own, or picked from your wallpaper", new Kit.Act() {
                @Override void run() {
                    Sheets.choose(a, "Colours", new String[]{"Purrcast", "From my wallpaper"}, Store.materialYou(a) ? 1 : 0, new Sheets.Pick() {
                        @Override public void pick(int i) {
                            Store.setMaterialYou(a, i == 1);
                            WidgetUpdater.updateSoon(a);
                            a.recolour();
                        }
                    });
                }
                @Override String button() { return Store.materialYou(a) ? "Wallpaper" : "Purrcast"; }
            });
        }
        g.flag("Animate on unlock", "The cats on your widgets move each time you open your phone", new Kit.Flag() {
            @Override boolean on() { return Store.animate(a); }
            @Override void set(boolean v) {
                Store.setAnimate(a, v);
                final Context app = a.getApplicationContext();
                Work.debounce("anim", 200, new Runnable() { @Override public void run() { Jobs.syncAnimService(app); } });
            }
        }).act("Test the animation", "", new Kit.Act() {
            @Override void run() {
                if (widgets == 0) {
                    ProgressShare.toast(a, "Add a widget first, then try again");
                    return;
                }
                Jobs.syncAnimService(a.getApplicationContext());
                Jobs.AnimService.play(a, "test");
                ProgressShare.toast(a, "Playing on your home screen now");
                scroll.postDelayed(new Runnable() { @Override public void run() { refresh(false); } }, 6000);
            }
            @Override String sub() {
                if (widgets == 0) return "No widgets on your home screen yet";
                String s = Jobs.AnimService.running ? "Ready for your next unlock" : "Not listening for unlocks";
                long at = Jobs.AnimService.lastPlayMs;
                return at <= 0 ? s : s + ". Last played " + app.skypix.core.Fmt.time(at / 1000L, java.util.TimeZone.getDefault().getOffset(at) / 1000, android.text.format.DateFormat.is24HourFormat(a), true);
            }
            @Override String button() { return "Play"; }
        });
    }

    private void festive() {
        group("Seasons and events").flag("Seasonal look", "Widgets dress up for the holidays and seasons where you are. In December the app joins in", new Kit.Flag() {
            @Override boolean on() { return Store.festiveOn(a); }
            @Override void set(boolean v) { Store.setFestiveOn(a, v); changed(); a.syncSnow(); }
        }).flag("Doomsday Week", "14 to 20 Dec: teal and iron, with a countdown", new Kit.Flag() {
            @Override boolean on() { return Store.doomsdayOn(a); }
            @Override void set(boolean v) { Store.setDoomsdayOn(a, v); changed(); a.syncSnow(); }
        }).flag("Falling snow", "In the app, 4 Dec to 3 Jan: a few white dots drifting down", new Kit.Flag() {
            @Override boolean on() { return Store.snowOn(a); }
            @Override void set(boolean v) { Store.setSnowOn(a, v); a.syncSnow(); }
        });
    }

    private void location() {
        group("Location").act("Location", "", new Kit.Act() {
            @Override void run() { if (Store.anyLocation(a)) a.openAppSettings(); else a.requestLocation(); }
            @Override String sub() { return Store.fine(a) ? "Precise, right to your street" : Store.coarse(a) ? "Approximate only" : "Not allowed yet"; }
            @Override String button() { return Store.fine(a) ? null : Store.coarse(a) ? "Open" : "Allow"; }
        }).act("In the background", "", new Kit.Act() {
            @Override void run() { if (button() != null) a.requestBackground(); }
            @Override String sub() {
                return Build.VERSION.SDK_INT < 29 ? "Widgets refresh your position automatically"
                        : Store.background(a) ? "Widgets follow you around" : "Widgets use your last known spot until you open Purrcast";
            }
            @Override String button() { return Build.VERSION.SDK_INT >= 29 && !Store.background(a) && Store.fine(a) ? "Allow" : null; }
        });
    }

    private void updates() {
        group("App updates").act("", "", new Kit.Act() {
            @Override void run() { a.updateTapped(); }
            @Override String title() { return "Purrcast " + AppUpdate.installedName(a); }
            @Override String sub() {
                AppUpdate.Info i = AppUpdate.available;
                if (AppUpdate.status.length() > 0) return AppUpdate.status;
                return i != null ? "Version " + i.name + " is ready" + (i.notes.length() > 0 ? ": " + i.notes : "") : "Look for a new version";
            }
            @Override String button() { return AppUpdate.available != null ? "Install" : "Check"; }
            @Override boolean strong() { return AppUpdate.available != null; }
        }).flag("Check automatically", "Once a day. Only contacts GitHub, nothing about you is sent", new Kit.Flag() {
            @Override boolean on() { return Store.autoUpdate(a); }
            @Override void set(boolean v) { Store.setAutoUpdate(a, v); }
        });
    }

    private Kit.Act sibling(final String pkg, final String key, final String what) {
        return new Kit.Act() {
            private boolean old() {
                String have = Trio.installedVersion(a, pkg), latest = Trio.latest.get(key);
                return have != null && latest != null && Trio.newer(latest, have);
            }
            @Override void run() {
                android.content.Intent i = a.getPackageManager().getLaunchIntentForPackage(pkg);
                if (i != null) {
                    try { a.startActivity(i); return; } catch (Throwable ignored) { }
                }
                a.open(Links.RELEASES);
            }
            @Override String sub() {
                if (!Trio.installed(a, pkg)) return what;
                return "Version " + Trio.installedVersion(a, pkg) + (old() ? ". " + Trio.latest.get(key) + " is out, open it to update" : Trio.latest.get(key) == null ? "" : ", up to date");
            }
            @Override String button() { return !Trio.installed(a, pkg) ? "Get" : old() ? "Update" : "Open"; }
            @Override boolean strong() { return Trio.installed(a, pkg) && old(); }
        };
    }

    private String club = "";

    private void trio() {
        group("The trio").act("Cat Club", "", new Kit.Act() {
            @Override void run() { Sheets.catClub(a); }
            @Override String sub() { return Store.streak(a) + " " + Store.streakLabel(a) + club; }
            @Override String button() { return "Look"; }
        }).act("Streak wallpaper", "", new Kit.Act() {
            @Override void run() { if (Store.rewardReady(a) > 0) a.claimStreakReward(); else Sheets.catClub(a); }
            @Override String sub() {
                int ready = Store.rewardReady(a), next = Store.rewardNext(a);
                return ready > 0 ? "Your day " + ready + " wallpaper is ready in Zamoled" : "Next one at day " + next + ", " + Math.max(0, next - Store.bestStreak(a)) + " to go";
            }
            @Override String button() { return Store.rewardReady(a) > 0 ? "Claim" : null; }
            @Override boolean strong() { return true; }
        }).act("Zamoled", "", sibling(Trio.ZAMOLED, "zamoled", "AMOLED wallpapers that make room for your widgets"))
                .act("Maps and Cats", "", sibling(Trio.MAPS, "mapsandcats", "Maps, navigation and cats to catch"))
                .act("Wallpaper for this weather", "", new Kit.Act() {
                    @Override void run() { Trio.open(a, "zamoled://weather?mood=" + a.currentMood(), Links.RELEASES); }
                    @Override String sub() { return "Zamoled makes a " + a.currentMood() + " one, ready to save"; }
                    @Override String button() { return "Make"; }
                    @Override boolean shown() { return Trio.installed(a, Trio.ZAMOLED); }
                });
    }

    private void about() {
        LinearLayout me = Kit.card(a, Ui.container(a), 20, 26, 20, 22);
        me.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView face = new ImageView(a);
        face.setImageResource(R.drawable.profile);
        face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        face.setClipToOutline(true);
        face.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        me.addView(face, new LinearLayout.LayoutParams(Ui.dp(a, 96), Ui.dp(a, 96)));
        me.addView(Kit.head(a, "Nikezvera", 21, Ui.onSurface(a)), Kit.lp(a, -2, -2, 14));
        me.addView(Kit.body(a, "Developer of Purrcast", 14, false, Ui.onSurfaceVar(a)), Kit.lp(a, -2, -2, 4));
        me.addView(Kit.mono(a, "Version " + AppUpdate.installedName(a), 13, Ui.onSurfaceVar(a)), Kit.lp(a, -2, -2, 8));
        col.addView(me, Kit.lp(a, -1, -2, 12));

        group("About Purrcast").act("Telegram", "@xnzvix", link("https://t.me/xnzvix"))
                .act("Source and releases", "On GitHub", link(Links.SOURCE))
                .act("Log for bug reports", "Stays on this phone until you share it. No places or searches", new Kit.Act() {
                    @Override void run() { Diag.share(a); }
                    @Override String button() { return "Share"; }
                })
                .act("Clear the log", "Starts it again from empty", new Kit.Act() {
                    @Override void run() { Diag.clear(a); ProgressShare.toast(a, "Log cleared"); }
                    @Override String button() { return "Clear"; }
                })
                .act("Open-source notices", "What Purrcast is built on", new Kit.Act() {
                    @Override void run() { Sheets.notices(a); }
                    @Override String button() { return "Read"; }
                });
    }

    private Kit.Act link(final String url) {
        return new Kit.Act() {
            @Override void run() { a.open(url); }
            @Override String button() { return "Open"; }
        };
    }

    // ---- page ----

    @Override public View view() { return scroll; }

    @Override public ViewGroup column() { return col; }

    @Override public void visible(boolean on) { }

    @Override public void tick(long now) { }

    @Override public void bind(Cards.Data d) {
        refresh(true);
        Trio.refresh(new Trio.Done() {
            @Override public void run() { Work.main(new Runnable() { @Override public void run() { if (a.alive()) refresh(false); } }); }
        });
    }

    /** Reads every setting again; {@code counts} also asks Android which widgets exist and what the siblings' streaks are. */
    void refresh(boolean counts) {
        units.set(Store.units(a).fahrenheit ? 1 : 0, true);
        Kit.show(region, !"auto".equals(Store.tempPref(a)));
        for (Kit.Group g : groups) g.refresh();
        Kit.show(error, Ui.lastError != null);
        if (Ui.lastError != null) Kit.text(error, "Last issue (please send this):\n" + Ui.lastError);
        if (!counts) return;
        final Context app = a.getApplicationContext();
        Work.run(new Runnable() {
            @Override public void run() {
                final int w = WidgetUpdater.count(app), p = Sheets.placed(app).size();
                String z = Trio.stat(app, "com.nikopick.zamoled.catclub"), m = Trio.stat(app, "app.mapsandcats.catclub");
                final String line = (z == null ? "" : " \u00b7 " + z) + (m == null ? "" : " \u00b7 " + m);
                Work.main(new Runnable() {
                    @Override public void run() {
                        if (!a.alive() || (w == widgets && p == placed && line.equals(club))) return;
                        widgets = w;
                        placed = p;
                        club = line;
                        refresh(false);
                    }
                });
            }
        });
    }
}
