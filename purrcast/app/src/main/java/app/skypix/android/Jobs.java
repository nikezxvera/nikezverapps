package app.skypix.android;

import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import app.skypix.core.Cards;
import app.skypix.weather.R;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;

/** Background scheduling using only platform APIs (JobScheduler + AlarmManager). */
public final class Jobs {
    private Jobs() {}

    static final int ID_PERIODIC = 1, ID_KICK = 2, ID_NEWS = 3, ID_MORNING = 4, ID_COMMUTE = 5;
    /** The Cat News bulletin goes out on every Nth hour of the day. */
    static final int NEWS_EVERY_HOURS = 2;
    static final String ACTION_NEWS = "app.skypix.NEWS", ACTION_MORNING = "app.skypix.MORNING", ACTION_COMMUTE = "app.skypix.COMMUTE", ACTION_STREAK = "app.skypix.STREAK";
    /** The streak nudge goes out around 8 pm. */
    static final int STREAK_HOUR = 20;
    private static final long PERIOD_MS = 30 * 60 * 1000L;

    /** Makes the scheduled work match what's enabled: widgets present, alerts, hourly briefing. */
    static void sync(Context ctx) {
        try {
            syncUnsafe(ctx);
        } catch (Throwable t) {
            Ui.report("Jobs.sync", t);
        }
    }

    private static void syncUnsafe(Context ctx) {
        Context app = ctx.getApplicationContext();
        // each step is isolated so one failure can never stop the others (the unlock listener most of all)
        try {
            JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            boolean needData = WidgetUpdater.count(app) > 0 || Store.alerts(app) || Store.hourly(app) || Store.morning(app) || Store.commute(app);
            if (needData && Store.anyLocation(app)) {
                if (js.getPendingJob(ID_PERIODIC) == null) {
                    js.schedule(new JobInfo.Builder(ID_PERIODIC, new ComponentName(app, UpdateService.class))
                            .setPeriodic(PERIOD_MS)
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setPersisted(true)
                            .build());
                }
            } else {
                js.cancel(ID_PERIODIC);
            }
        } catch (Throwable t) {
            Ui.report("Jobs.periodic", t);
        }
        try {
            if (Store.hourly(app) && Store.anyLocation(app)) scheduleNewsAlarm(app);
            else cancelAlarm(app, ACTION_NEWS, 0);
            if (Store.morning(app) && Store.anyLocation(app)) scheduleMorningAlarm(app);
            else cancelAlarm(app, ACTION_MORNING, 1);
            if (Store.commute(app) && Store.anyLocation(app)) scheduleCommuteAlarm(app);
            else cancelAlarm(app, ACTION_COMMUTE, 2);
            scheduleStreakAlarm(app);
        } catch (Throwable t) {
            Ui.report("Jobs.alarm", t);
        }
        try {
            syncAnimService(app);
        } catch (Throwable t) {
            Ui.report("Jobs.animService", t);
        }
    }

    /** Runs the unlock-animation listener only while it's enabled and there is a widget to animate. */
    static void syncAnimService(Context app) {
        Intent i = new Intent(app, AnimService.class);
        if ((Store.animate(app) && WidgetUpdater.count(app) > 0) || WidgetUpdater.clockCount(app) > 0) {
            try {
                app.startForegroundService(i);
            } catch (RuntimeException e) {
                // started from the background on a restricted OS version; it will start next time the app is opened
            }
        } else {
            app.stopService(i);
        }
    }

    /** Refresh as soon as possible (one-shot). */
    static void kick(Context ctx) {
        try {
            Context app = ctx.getApplicationContext();
            if (!Store.anyLocation(app)) return;
            JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            js.schedule(new JobInfo.Builder(ID_KICK, new ComponentName(app, UpdateService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setOverrideDeadline(15000)
                    .build());
        } catch (Throwable t) {
            Ui.report("Jobs.kick", t);
        }
    }

    private static PendingIntent alarmIntent(Context app, String action, int code) {
        return PendingIntent.getBroadcast(app, code, new Intent(app, AlarmReceiver.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Next news slot: the next hour divisible by {@link #NEWS_EVERY_HOURS} (e.g. 8, 10, 12 ...). */
    static void scheduleNewsAlarm(Context app) {
        Calendar c = Calendar.getInstance();
        int next = (c.get(Calendar.HOUR_OF_DAY) / NEWS_EVERY_HOURS + 1) * NEWS_EVERY_HOURS;
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 20);
        c.set(Calendar.MILLISECOND, 0);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.add(Calendar.HOUR_OF_DAY, next);
        set(app, c.getTimeInMillis(), alarmIntent(app, ACTION_NEWS, 0));
    }

    static void scheduleMorningAlarm(Context app) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, Store.morningHour(app));
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 30);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis() + 60000L) c.add(Calendar.DAY_OF_YEAR, 1);
        set(app, c.getTimeInMillis(), alarmIntent(app, ACTION_MORNING, 1));
    }

    /** The evening streak nudge. It used to hang on a check every minute that only ran while there was a widget. */
    static void scheduleStreakAlarm(Context app) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, STREAK_HOUR);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 40);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis() + 60000L) c.add(Calendar.DAY_OF_YEAR, 1);
        set(app, c.getTimeInMillis(), alarmIntent(app, ACTION_STREAK, 3));
    }

    /** Next commute heads-up: {@link Store#COMMUTE_LEAD_MIN} minutes before the earliest enabled leave time (skipping weekends if chosen). */
    static void scheduleCommuteAlarm(Context app) {
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        int[] mins = {Store.commuteOut(app), Store.commuteBack(app)};
        boolean[] on = {Store.commuteOutOn(app), Store.commuteBackOn(app)};
        for (int slot = 0; slot < 2; slot++) {
            if (!on[slot]) continue;
            for (int day = 0; day < 8; day++) {
                Calendar c = Calendar.getInstance();
                c.add(Calendar.DAY_OF_YEAR, day);
                c.set(Calendar.HOUR_OF_DAY, mins[slot] / 60);
                c.set(Calendar.MINUTE, mins[slot] % 60);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                if (Store.commuteWeekdays(app)) {
                    int dow = c.get(Calendar.DAY_OF_WEEK);
                    if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) continue;
                }
                long at = c.getTimeInMillis() - Store.COMMUTE_LEAD_MIN * 60000L;
                if (at <= now + 20000L) continue;
                best = Math.min(best, at);
                break;
            }
        }
        if (best == Long.MAX_VALUE) cancelAlarm(app, ACTION_COMMUTE, 2);
        else set(app, best, alarmIntent(app, ACTION_COMMUTE, 2));
    }

    private static void set(Context app, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static void cancelAlarm(Context app, String action, int code) {
        ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).cancel(alarmIntent(app, action, code));
    }

    private static void scheduleJob(Context app, int id) {
        JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        js.schedule(new JobInfo.Builder(id, new ComponentName(app, UpdateService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setOverrideDeadline(60000)
                .build());
    }

    public static final class UpdateService extends JobService {
        private final java.util.HashMap<Integer, Thread> running = new java.util.HashMap<Integer, Thread>();

        @Override
        public boolean onStartJob(final JobParameters params) {
            final Context app = getApplicationContext();
            final int id = params.getJobId();
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        if (id == ID_NEWS) {
                            Updater.runNews(app);
                        } else if (id == ID_MORNING) {
                            Updater.runMorning(app);
                        } else if (id == ID_COMMUTE) {
                            Updater.runCommute(app);
                        } else {
                            Updater.run(app, Store.background(app), 8000, id == ID_KICK ? 5 * 60 * 1000L : 15 * 60 * 1000L);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        boolean mine;
                        synchronized (running) {
                            mine = running.get(id) == Thread.currentThread();
                            if (mine) running.remove(id);
                        }
                        if (mine) jobFinished(params, false);   // Android already ended a stopped job itself
                    }
                }
            }, "skypix-update");
            synchronized (running) { running.put(id, t); }
            t.start();
            return true;
        }

        /** Android wants the job to stop (no network, too long): stop the download and ask for another turn. */
        @Override
        public boolean onStopJob(JobParameters params) {
            Thread t;
            synchronized (running) { t = running.remove(params.getJobId()); }
            if (t != null) t.interrupt();
            return true;
        }
    }


    /**
     * Listens for the phone being unlocked and plays a short animation on the widgets.
     * Android only delivers the unlock broadcast to a running process, hence the (silent, minimised)
     * foreground service. It does nothing else and can be switched off in settings.
     */
    public static final class AnimService extends Service {
        static volatile boolean running;
        static volatile long lastPlayMs;
        private static volatile int generation;

        static volatile String lastTrigger = "";

        /** Plays the animation once on every widget. A newer call cancels an older one. */
        static void play(final Context ctx, final String trigger) {
            final Context app = ctx.getApplicationContext();
            final int gen = ++generation;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        if (!Store.animate(app)) return;
                        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                        if (pm != null && pm.isPowerSaveMode()) {
                            lastTrigger = trigger + " (skipped: battery saver)";
                            return;
                        }
                        Cards.Data d = Store.data(app);
                        if (!d.ready() && WidgetUpdater.clockCount(app) == 0) {   // clocks play without weather
                            lastTrigger = trigger + " (skipped: no weather yet)";
                            return;
                        }
                        // let the launcher finish its own unlock transition before the flipbook starts
                        Thread.sleep(trigger.equals("test") ? 0 : 400);
                        if (gen != generation) return;
                        lastPlayMs = System.currentTimeMillis();
                        lastTrigger = trigger;
                        long ms = WidgetUpdater.animateAll(app, Ui.isDark(app));
                        if (ms > 0) Thread.sleep(ms + 200);
                    } catch (Throwable e) {
                        Ui.report("animation", e);
                    } finally {
                        // whatever happened, the still widgets come back with the right minute (a newer play does it for an older one)
                        if (gen == generation && WidgetUpdater.playing) {
                            WidgetUpdater.playing = false;
                            WidgetUpdater.updateAll(app);
                        }
                    }
                }
            }, "skypix-anim").start();
        }

        private static final java.util.concurrent.ExecutorService TICKER = java.util.concurrent.Executors.newSingleThreadExecutor();

        /** Redraw the clock widgets off the main thread. */
        static void tickClocks(final Context c) {
            final Context app = c.getApplicationContext();
            TICKER.execute(new Runnable() {
                @Override public void run() {
                    try {
                        if (WidgetUpdater.clockCount(app) > 0) WidgetUpdater.updateClocks(app);
                    } catch (Throwable t) {
                        Ui.report("clock tick", t);
                    }
                }
            });
        }

        private final BroadcastReceiver screen = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                String act = i.getAction();
                if (Intent.ACTION_TIME_TICK.equals(act)) {
                    tickClocks(c);
                    return;
                }
                tickClocks(c);
                String why = Intent.ACTION_SCREEN_ON.equals(act) ? "screen on" : "unlock";
                if (Intent.ACTION_SCREEN_ON.equals(act)) {
                    // phones with no lock screen never send USER_PRESENT-after-unlock, so start right away
                    KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
                    if (km != null && km.isKeyguardLocked()) return;
                }
                play(c, why);
            }
        };

        @Override
        public void onCreate() {
            super.onCreate();
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("anim", "Widget animations", NotificationManager.IMPORTANCE_MIN));
            Intent open = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            Notification n = new Notification.Builder(this, "anim")
                    .setSmallIcon(R.drawable.ic_stat_weather)
                    .setContentTitle("Keeping widgets live")
                    .setContentText("Tap to manage")
                    .setContentIntent(PendingIntent.getActivity(this, 21, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(7, n);
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_USER_PRESENT);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(screen, f);
            running = true;
        }

        @Override
        public int onStartCommand(Intent intent, int flags, int startId) {
            return START_STICKY;
        }

        @Override
        public IBinder onBind(Intent intent) {
            return null;
        }

        @Override
        public void onDestroy() {
            running = false;
            try {
                unregisterReceiver(screen);
            } catch (IllegalArgumentException ignored) {
            }
            super.onDestroy();
        }
    }

    public static final class AlarmReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            Context app = ctx.getApplicationContext();
            String action = intent.getAction();
            try {
                if (ACTION_MORNING.equals(action)) {
                    if (Store.morning(app)) {
                        scheduleMorningAlarm(app);
                        scheduleJob(app, ID_MORNING);
                    }
                } else if (ACTION_COMMUTE.equals(action)) {
                    if (Store.commute(app)) {
                        scheduleCommuteAlarm(app);
                        scheduleJob(app, ID_COMMUTE);
                    }
                } else if (ACTION_STREAK.equals(action)) {
                    scheduleStreakAlarm(app);
                    Notifier.streakReminder(app);
                } else if (Store.hourly(app)) {
                    scheduleNewsAlarm(app);
                    scheduleJob(app, ID_NEWS);
                }
            } catch (Throwable t) {
                Ui.report("alarm", t);
            }
        }
    }

    public static final class BootReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            Context app = ctx.getApplicationContext();
            sync(app);
            kick(app);
        }
    }
}
