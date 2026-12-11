package app.skypix.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;

import app.skypix.core.CatNews;
import app.skypix.core.Commute;
import app.skypix.core.Outfit;
import app.skypix.core.Icon;
import app.skypix.core.Insights;
import app.skypix.core.Place;
import app.skypix.core.Units;
import app.skypix.core.Weather;
import app.skypix.core.Wmo;
import app.skypix.weather.R;

import java.util.Calendar;
import java.util.List;

final class Notifier {
    private Notifier() {}

    static final String CH_ALERTS = "alerts";
    static final String CH_EMERGENCY = "emergency";
    static final String CH_NEWS = "news";
    static final String CH_MORNING = "morning";
    static final String CH_UPDATES = "updates";
    static final String CH_COMMUTE = "commute";
    static final String CH_STREAK = "streak";
    private static final int ID_NEWS = 1001, ID_MORNING = 1002, ID_UPDATE = 1003, ID_COMMUTE = 1010, ID_STREAK = 1020;
    private static final int[] STREAK_MILESTONES = {7, 14, 30, 50, 100};

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel alerts = new NotificationChannel(CH_ALERTS, "Weather alerts", NotificationManager.IMPORTANCE_HIGH);
        alerts.setDescription("Bring-an-umbrella nudges, heat, UV, wind and air quality heads-ups");
        NotificationChannel emergency = new NotificationChannel(CH_EMERGENCY, "Emergency weather alerts", NotificationManager.IMPORTANCE_HIGH);
        emergency.setDescription("Floods, thunderstorms and damaging wind. Loud and impossible to miss");
        emergency.enableVibration(true);
        emergency.setVibrationPattern(new long[]{0, 400, 150, 400, 150, 700});
        emergency.enableLights(true);
        emergency.setLightColor(0xFFFF5A5F);
        emergency.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationChannel news = new NotificationChannel(CH_NEWS, "Cat weather news", NotificationManager.IMPORTANCE_LOW);
        news.setDescription("A cat-voiced weather bulletin every two hours");
        news.setShowBadge(false);
        NotificationChannel morning = new NotificationChannel(CH_MORNING, "Morning briefing", NotificationManager.IMPORTANCE_DEFAULT);
        morning.setDescription("What the day looks like and what to carry");
        NotificationChannel updates = new NotificationChannel(CH_UPDATES, "App updates", NotificationManager.IMPORTANCE_LOW);
        updates.setDescription("Tells you when a new version of Purrcast is ready");
        updates.setShowBadge(false);
        NotificationChannel commute = new NotificationChannel(CH_COMMUTE, "Commute rain check", NotificationManager.IMPORTANCE_HIGH);
        commute.setDescription("A heads-up before you leave when rain will meet your trip");
        NotificationChannel streak = new NotificationChannel(CH_STREAK, "Cat Club streaks", NotificationManager.IMPORTANCE_DEFAULT);
        streak.setDescription("Evening nudges and milestone celebrations for your daily streak");
        streak.setShowBadge(false);
        nm.createNotificationChannel(commute);
        nm.createNotificationChannel(streak);
        nm.createNotificationChannel(alerts);
        nm.createNotificationChannel(emergency);
        nm.createNotificationChannel(news);
        nm.createNotificationChannel(morning);
        nm.createNotificationChannel(updates);
        nm.deleteNotificationChannel("hourly");
    }

    private static PendingIntent open(Context c, int req) {
        Intent i = new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Bitmap largeIcon(Context c, Icon icon) { return largeIcon(c, icon, true); }

    /** {@code festive} false keeps the plain icon (emergency alerts stay serious). */
    private static Bitmap largeIcon(Context c, Icon icon, boolean festive) {
        // Christmas Week: Santa cat in the weather's mood (Christmas Day: the day mood), fitted into the square; not a hero cat
        app.skypix.core.Festive.Info f = Store.festive(c);
        if (festive && f.phase == app.skypix.core.Festive.Phase.CHRISTMAS && app.skypix.core.Glyphs.cats) {
            Bitmap big = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
            AndroidGfx g = new AndroidGfx(new android.graphics.Canvas(big));
            g.emojiFit("santacat_" + app.skypix.core.Festive.trioMood(app.skypix.core.Glyphs.catFor(icon), f.peak()), 0, 0, 192, 192);
            return big;
        }
        Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        app.skypix.core.Glyphs.draw(new AndroidGfx(new android.graphics.Canvas(b)), icon, 0, 0, 128, -1);
        return b;
    }

    private static boolean inQuietHours(Context c) {
        if (!Store.quiet(c)) return false;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int s = Store.quietStart(c), e = Store.quietEnd(c);
        return s > e ? (h >= s || h < e) : (h >= s && h < e);
    }

    private static Notification.Builder builder(Context c, String channel) {
        return Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, channel) : new Notification.Builder(c);
    }

    /** The "Cat News" bulletin, every two hours. */
    static void news(Context c, Place p, Weather w) {
        if (!Store.hourly(c) || !Store.notificationsAllowed(c) || inQuietHours(c)) return;
        ensureChannels(c);
        long now = System.currentTimeMillis() / 1000L;
        CatNews.Bulletin n = CatNews.news(w, Store.units(c), p.shortName(), now);
        Notification.Builder b = builder(c, CH_NEWS);
        b.setSmallIcon(R.drawable.ic_stat_weather)
                .setLargeIcon(largeIcon(c, n.icon))
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setStyle(new Notification.BigTextStyle().bigText(n.big))
                .setSubText(p.shortName())
                .setColor(0xFF1A73E8)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(open(c, 11));
        post(c, ID_NEWS, b.build());
    }

    /** Good-morning briefing. */
    static void morning(Context c, Place p, Weather w) {
        if (!Store.morning(c) || !Store.notificationsAllowed(c)) return;
        ensureChannels(c);
        long now = System.currentTimeMillis() / 1000L;
        if (w.dayIndex(now) >= w.dMax.length) return;
        CatNews.Bulletin n = CatNews.morning(w, Store.units(c), p.shortName(), now);
        Outfit.Pick wear = Outfit.today(w, Store.units(c), now);
        String wearLine = wear.detail.length() > 0 ? "\nWear: " + wear.title + ". " + wear.detail + "." : "";
        Notification.Builder b = builder(c, CH_MORNING);
        b.setSmallIcon(R.drawable.ic_stat_weather)
                .setLargeIcon(largeIcon(c, n.icon))
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setStyle(new Notification.BigTextStyle().bigText(n.big + wearLine))
                .setSubText(p.shortName())
                .setColor(0xFFF29900)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_RECOMMENDATION)
                .setContentIntent(open(c, 13));
        post(c, ID_MORNING, b.build());
    }

    /** "Rain at 5:30, leave early": checks today's leave times that are about to come up and posts one heads-up per trip. */
    static void commute(Context c, Place p, Weather w) {
        if (!Store.commute(c) || !Store.notificationsAllowed(c)) return;
        Calendar now = Calendar.getInstance();
        int dow = now.get(Calendar.DAY_OF_WEEK);
        if (Store.commuteWeekdays(c) && (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY)) return;
        long nowSec = now.getTimeInMillis() / 1000L;
        int[] mins = {Store.commuteOut(c), Store.commuteBack(c)};
        boolean[] on = {Store.commuteOutOn(c), Store.commuteBackOn(c)};
        String[] names = {"Heading out", "Heading home"};
        for (int slot = 0; slot < 2; slot++) {
            if (!on[slot]) continue;
            Calendar leave = (Calendar) now.clone();
            leave.set(Calendar.HOUR_OF_DAY, mins[slot] / 60);
            leave.set(Calendar.MINUTE, mins[slot] % 60);
            leave.set(Calendar.SECOND, 0);
            leave.set(Calendar.MILLISECOND, 0);
            long leaveAt = leave.getTimeInMillis() / 1000L;
            long until = leaveAt - nowSec;
            if (until < -5 * 60L || until > (Store.COMMUTE_LEAD_MIN + 15) * 60L) continue;
            Commute.Advice a = Commute.check(w, Store.units(c), leaveAt, Store.commuteTrip(c));
            if (!a.worthAlert()) continue;
            if (!Store.markSeen(c, "commute:" + Store.dayNumber() + ":" + slot)) continue;
            ensureChannels(c);
            Notification.Builder b = builder(c, CH_COMMUTE);
            b.setSmallIcon(R.drawable.ic_stat_weather)
                    .setLargeIcon(largeIcon(c, Icon.UMBRELLA))
                    .setContentTitle(a.title)
                    .setContentText(a.text)
                    .setStyle(new Notification.BigTextStyle().bigText(a.text + "\n" + names[slot] + " at " + Store.units(c).time(leaveAt, w.utcOffset, true) + " \u00b7 " + p.shortName()))
                    .setColor(0xFF1A73E8)
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_RECOMMENDATION)
                    .setContentIntent(open(c, 15));
            if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH);
            post(c, ID_COMMUTE + slot, b.build());
        }
    }

    /** Evening nudge at 8 pm when the streak is active but the app hasn't been opened today. */
    static void streakReminder(Context c) {
        int s = Store.streak(c);
        if (s < 2 || !Store.notificationsAllowed(c) || inQuietHours(c)) return;
        if (Store.streakLast(c) == Store.dayNumber()) return;
        if (!Store.markSeen(c, "streak:remind:" + Store.dayNumber())) return;
        ensureChannels(c);
        Notification.Builder b = builder(c, CH_STREAK);
        b.setSmallIcon(R.drawable.ic_stat_weather)
                .setContentTitle("Day " + s + " — still going?")
                .setContentText("Open Purrcast before midnight to keep your streak alive.")
                .setAutoCancel(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(open(c, 20));
        post(c, ID_STREAK, b.build());
    }

    /** Fires once per milestone (7, 14, 30, 50, 100) the first time the streak reaches it. */
    static void checkStreakMilestone(Context c, int streak) {
        for (int m : STREAK_MILESTONES) {
            if (streak < m) break;
            if (!Store.markSeen(c, "streak:milestone:" + m)) continue;
            ensureChannels(c);
            Notification.Builder b = builder(c, CH_STREAK);
            b.setSmallIcon(R.drawable.ic_stat_weather)
                    .setContentTitle("Day " + m + "!")
                    .setContentText(streakMilestoneBody(m))
                    .setAutoCancel(true)
                    .setShowWhen(false)
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setContentIntent(open(c, 22));
            post(c, ID_STREAK + m, b.build());
        }
    }

    private static String streakMilestoneBody(int days) {
        if (days >= 100) return "One hundred days. Your cat is unstoppable.";
        if (days >= 50)  return "Fifty days in. Legendary territory.";
        if (days >= 30)  return "One month. That is a serious streak.";
        if (days >= 14)  return "Two weeks — your streak is heating up.";
        return "One week in. Your cat is on a roll.";
    }

    static void updateAvailable(Context c, String versionName, String notes) {
        if (!Store.notificationsAllowed(c)) return;
        ensureChannels(c);
        Notification.Builder b = builder(c, CH_UPDATES);
        b.setSmallIcon(R.drawable.ic_stat_weather)
                .setLargeIcon(largeIcon(c, Icon.SUN))
                .setContentTitle("Purrcast " + versionName + " is ready")
                .setContentText(notes.length() > 0 ? notes : "Open Purrcast to install the update")
                .setStyle(new Notification.BigTextStyle().bigText((notes.length() > 0 ? notes + "\n" : "") + "Open Purrcast and tap Install."))
                .setColor(0xFF1A73E8)
                .setAutoCancel(true)
                .setContentIntent(open(c, 14));
        post(c, ID_UPDATE, b.build());
    }

    static void alerts(Context c, Place p, Weather w) {
        if (!Store.alerts(c) || !Store.notificationsAllowed(c)) return;
        long now = System.currentTimeMillis() / 1000L;
        Units u = Store.units(c);
        List<Insights.Insight> list = Insights.compute(w, u, now);
        for (Insights.Insight in : list) {
            if (in.sev < Insights.NOTICE) continue;
            if (in.at != 0 && in.at - now > 4 * 3600L) continue;
            if (!Store.markSeen(c, in.key)) continue;
            ensureChannels(c);
            boolean emergency = in.sev >= Insights.WARNING;
            Notification.Builder b = builder(c, emergency ? CH_EMERGENCY : CH_ALERTS);
            b.setSmallIcon(R.drawable.ic_stat_weather)
                    .setLargeIcon(largeIcon(c, emergency ? Icon.STORM : in.icon, !emergency))
                    .setContentTitle(CatNews.alertTitle(in))
                    .setContentText(in.detail + " \u00b7 " + p.shortName())
                    .setStyle(new Notification.BigTextStyle().bigText(CatNews.alertBody(in) + "\n" + p.title()))
                    .setColor(emergency ? 0xFFFF5A5F : 0xFFFFB020)
                    .setAutoCancel(true)
                    .setCategory(emergency ? Notification.CATEGORY_ALARM : Notification.CATEGORY_RECOMMENDATION)
                    .setContentIntent(open(c, 12));
            if (emergency) b.setVisibility(Notification.VISIBILITY_PUBLIC);
            if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH);
            post(c, in.key.hashCode(), b.build());
        }
    }

    private static void post(Context c, int id, Notification n) {
        try {
            c.getSystemService(NotificationManager.class).notify(id, n);
        } catch (SecurityException ignored) {
        }
    }
}
